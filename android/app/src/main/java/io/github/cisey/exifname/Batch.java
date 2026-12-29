package io.github.cisey.exifname;

import java.io.*;
import java.util.*;
import java.util.zip.*;

/** Stages an all-or-nothing verified ZIP; never opens a source for writing. */
final class Batch {
    static final int MAX_FILES=20;
    static final long MAX_INPUT_BYTES=120L*1024*1024;
    private Batch(){}
    interface Source { InputStream open() throws IOException; }
    interface Checker { void decode(Cleaner.Result result) throws IOException; }
    static final class Item {
        final Source source;
        final String stem,extension;
        final byte[] sourceDigest;
        Item(Source source,String stem,String extension,byte[] digest){
            this.source=source;this.stem=stem;this.extension=extension;this.sourceDigest=digest.clone();
        }
    }
    private static final class Proof {
        final byte[] hash;
        final long crc,size;
        Proof(byte[] hash,long crc,long size){this.hash=hash;this.crc=crc;this.size=size;}
    }
    static void verifyCopy(File expected,InputStream actual) throws IOException {
        if(actual==null)throw new IOException("Cannot reopen destination for verification");
        try(InputStream ref=new BufferedInputStream(new FileInputStream(expected));
            InputStream result=new BufferedInputStream(actual)){
            byte[] a=new byte[8192],b=new byte[8192];int na;
            while((na=readBlock(ref,a))>0){
                int nb=readBlock(result,b);
                if(nb!=na)throw new IOException("Destination ZIP length mismatch");
                for(int i=0;i<na;i++)if(a[i]!=b[i])throw new IOException("Destination ZIP bytes mismatch");
            }
            if(result.read()!=-1)throw new IOException("Destination has trailing bytes");
        }
    }
    private static int readBlock(InputStream in,byte[] buffer) throws IOException {
        int total=0;
        while(total<buffer.length){
            int n=in.read(buffer,total,buffer.length-total);
            if(n<0)break;
            if(n==0)throw new IOException("Cannot read destination ZIP");
            total+=n;
        }
        return total;
    }
    static File stage(File cache,List<Item> items, Checker checker) throws IOException {
        if(items.size()>MAX_FILES)throw new IOException("Too many files");
        ArrayList<String> names=new ArrayList<>(), extensions=new ArrayList<>();
        for(Item item:items){names.add(item.stem);extensions.add(item.extension);}
        Names.validateAll(names,extensions);
        File tmp=File.createTempFile("exifname-", ".zip", cache);
        LinkedHashMap<String,Proof> expected=new LinkedHashMap<>();
        boolean complete=false;
        try{
            long total=0;
            try(ZipOutputStream zip=new ZipOutputStream(new BufferedOutputStream(new FileOutputStream(tmp)))){
                for(Item item:items){
                    byte[] source;
                    try(InputStream in=item.source.open()){
                        if(in==null)throw new IOException("Cannot read file");
                        source=Cleaner.read(in);
                    }
                    total+=source.length;
                    if(total>MAX_INPUT_BYTES)throw new IOException("Batch exceeds 120 MiB");
                    if(!Arrays.equals(item.sourceDigest,Cleaner.sha().digest(source)))
                        throw new IOException("Source changed; select again.");
                    Cleaner.Result clean=Cleaner.clean(source);
                    if(!clean.extension.equals(item.extension))throw new IOException("Source format changed; select again.");
                    checker.decode(clean);
                    String output=item.stem+"."+clean.extension;
                    CRC32 crc=new CRC32();crc.update(clean.bytes);
                    ZipEntry entry=new ZipEntry(output);entry.setMethod(ZipEntry.STORED);
                    entry.setSize(clean.bytes.length);entry.setCompressedSize(clean.bytes.length);entry.setCrc(crc.getValue());
                    Calendar neutral=Calendar.getInstance();neutral.clear();neutral.set(2000,Calendar.JANUARY,1,0,0,0);
                    entry.setTime(neutral.getTimeInMillis());
                    zip.putNextEntry(entry);zip.write(clean.bytes);zip.closeEntry();
                    expected.put(output,new Proof(Cleaner.sha().digest(clean.bytes),crc.getValue(),clean.bytes.length));
                }
            }
            // Verify the actual staged file, independent of ZipOutputStream's in-memory records.
            try(ZipFile zip=new ZipFile(tmp)){
                if(zip.size()!=expected.size())throw new IOException("ZIP entry count mismatch");
                Set<String> seen=new HashSet<>();
                Enumeration<? extends ZipEntry> enumeration=zip.entries();
                while(enumeration.hasMoreElements()){
                    ZipEntry entry=enumeration.nextElement();
                    Proof proof=expected.get(entry.getName());
                    if(proof==null||!seen.add(entry.getName())||entry.isDirectory()||
                        entry.getMethod()!=ZipEntry.STORED||entry.getSize()!=proof.size||
                        entry.getCrc()!=proof.crc)throw new IOException("ZIP entry metadata mismatch");
                    CRC32 crc=new CRC32();java.security.MessageDigest hash=Cleaner.sha();long size=0;
                    try(InputStream in=zip.getInputStream(entry)){
                        byte[] buffer=new byte[8192];int n;
                        while((n=in.read(buffer))!=-1){crc.update(buffer,0,n);hash.update(buffer,0,n);size+=n;}
                    }
                    if(size!=proof.size||crc.getValue()!=proof.crc||!Arrays.equals(hash.digest(),proof.hash))
                        throw new IOException("ZIP entry data mismatch");
                }
            }
            complete=true;return tmp;
        }finally{if(!complete)tmp.delete();}
    }
}
