package io.github.cisey.exifname;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;
import java.security.*;

/** Strict, deliberately limited container-only scrubber. No decoding/re-encoding. */
public final class Cleaner {
    private Cleaner() {}
    public static final int MAX_BYTES = 20 * 1024 * 1024;
    public static final long MAX_PIXELS = 16_000_000L;
    public static final int MAX_SIDE=16_384;
    static final byte[] PNG = {(byte)137,80,78,71,13,10,26,10};
    static final byte[] EXIF = {'E','x','i','f',0,0};
    public static class Unsafe extends IOException {
        public Unsafe(String why) { super(why); }
    }
    public static final class Result {
        public final byte[] bytes;
        public final String extension;
        public final int width, height;
        final byte[] raster;
        Result(byte[] bytes, String ext, int width, int height, byte[] raster) {
            this.bytes=bytes; this.extension=ext; this.width=width; this.height=height; this.raster=raster;
        }
    }
    static void require(boolean yes, String reason) throws Unsafe { if (!yes) throw new Unsafe(reason); }
    static int u(byte[] b,int p) { return b[p]&255; }
    static int be16(byte[] b,int p) { return (u(b,p)<<8)|u(b,p+1); }
    static long be32(byte[] b,int p) { return ((long)be16(b,p)<<16)|be16(b,p+2); }
    static boolean starts(byte[] b,int p,int end,byte[] prefix) {
        if (p<0 || end-p<prefix.length) return false;
        for(int i=0;i<prefix.length;i++) if (b[p+i]!=prefix[i]) return false;
        return true;
    }
    static boolean starts(byte[] b,int p,int end,String prefix) {return starts(b,p,end,prefix.getBytes(StandardCharsets.US_ASCII));}
    static MessageDigest sha() {
        try { return MessageDigest.getInstance("SHA-256"); }
        catch(NoSuchAlgorithmException impossible) { throw new AssertionError(impossible); }
    }
    static void size(long w,long h) throws Unsafe {
        require(w>0 && h>0 && w<=MAX_SIDE && h<=MAX_SIDE && w*h<=MAX_PIXELS,"Image dimensions exceed pilot limit");
    }
    public static byte[] read(InputStream input) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf=new byte[8192]; int n;
        while((n=input.read(buf))!=-1){require(n>0 && (long)out.size()+n<=MAX_BYTES,"File exceeds 20 MiB");out.write(buf,0,n);}
        return out.toByteArray();
    }
    public static Result clean(byte[] input) throws IOException {
        require(input.length>=8 && input.length<=MAX_BYTES,"Unsupported file size");
        Result a=parse(input);
        Result b=parse(a.bytes);
        require(Arrays.equals(a.raster,b.raster) && Arrays.equals(a.bytes,b.bytes)
            && a.width==b.width && a.height==b.height && a.extension.equals(b.extension),
            "Output could not be independently reparsed");
        return a;
    }
    static Result parse(byte[] b) throws IOException {
        if(starts(b,0,b.length,PNG)) return png(b);
        if(u(b,0)==255 && u(b,1)==216) return jpeg(b);
        throw new Unsafe("Only JPEG and PNG are supported");
    }
    // Inspect only IFD0 orientation. Dropping an IFD0 orientation other than 1 is
    // not safe because it would alter the user's displayed orientation.
    static void exifOrientation(byte[] b,int p,int end) throws Unsafe {
        require(end-p>=8,"Malformed EXIF");
        boolean le=u(b,p)=='I' && u(b,p+1)=='I';
        require(le || (u(b,p)=='M' && u(b,p+1)=='M'), "Malformed EXIF byte order");
        require(t16(b,p+2,le)==42,"Malformed EXIF type");
        long off=t32(b,p+4,le);
        require(off>=8 && off<=end-p-2,"Malformed EXIF IFD0");
        int q=p+(int)off, n=t16(b,q,le); q+=2;
        require((long)q+12L*n+4<=end,"Malformed EXIF directory");
        boolean seen=false;
        for(int i=0;i<n;i++,q+=12) if(t16(b,q,le)==274){
            require(!seen && t16(b,q+2,le)==3 && t32(b,q+4,le)==1,
                "Ambiguous EXIF orientation");
            require(t16(b,q+8,le)==1,"Rotated/mirrored EXIF: pilot will not change orientation");
            seen=true;
        }
    }
    static int t16(byte[] b,int p,boolean le) {return le ? u(b,p)|(u(b,p+1)<<8):be16(b,p);}
    static long t32(byte[] b,int p,boolean le) {return le ? (long)t16(b,p,true)|((long)t16(b,p+2,true)<<16):be32(b,p);}
    static void checkPhotoshop(byte[] b,int p,int end) throws Unsafe {
        require(starts(b,p,end,"Photoshop 3.0\0"),"Unknown APP13");
        p+=14;
        while(p<end){
            require(end-p>=12 && starts(b,p,end,"8BIM"),"Malformed Photoshop resource");
            int id=be16(b,p+4);p+=6;
            int nameLen=u(b,p),nameField=(nameLen+2)&~1;
            require(p+nameField+4<=end,"Malformed Photoshop resource name");p+=nameField;
            long size=be32(b,p);p+=4;
            require(size<=end-p && p+size+(size&1)<=end,"Malformed Photoshop resource size");
            // Only known removable metadata/preview resources. Do not silently
            // discard ICC, profile/unknown resources, or XMP orientation.
            require(id==0x0404 || id==0x0409 || id==0x040a || id==0x040b || id==0x040c || id==0x0425,
                "Unknown Photoshop resource or colour profile");
            p+=(int)(size+(size&1));
        }
    }
    static final class Huff {
        final int[] min=new int[17],max=new int[17],base=new int[17];
        final int[] values;
        Huff(byte[] b,int lengths,int start,int count) throws Unsafe {
            values=new int[count];
            Arrays.fill(max,-1);int code=0,index=0;
            for(int n=1;n<=16;n++){
                int c=u(b,lengths+n-1);min[n]=code;max[n]=c==0?-1:code+c-1;base[n]=index;
                require(code+c < (1<<n),"Huffman table exhausts reserved all-ones code");
                code=(code+c)<<1;index+=c;
            }
            for(int i=0;i<count;i++)values[i]=u(b,start+i);
        }
        int decode(Bits bits) throws Unsafe {
            int code=0;
            for(int n=1;n<=16;n++){
                code=(code<<1)|bits.bit();
                if(code>=min[n] && code<=max[n])return values[base[n]+code-min[n]];
            }
            throw new Unsafe("JPEG entropy has invalid Huffman code");
        }
    }
    static final class Bits {
        final byte[] b;int pos, end, current, left;
        Bits(byte[] b,int pos,int end){this.b=b;this.pos=pos;this.end=end;}
        int bit() throws Unsafe {
            if(left==0){
                require(pos<end,"Truncated JPEG entropy");
                current=u(b,pos++);left=8;
                if(current==255){require(pos<end && u(b,pos)==0,"Unexpected JPEG entropy marker");pos++;}
            }
            return (current>>--left)&1;
        }
        void discard(int count) throws Unsafe {for(int i=0;i<count;i++)bit();}
        void align() throws Unsafe {
            while(left>0)require(bit()==1,"Invalid JPEG pad bits");
        }
        void restart(int expected) throws Unsafe {
            align();require(pos+2<=end && u(b,pos)==255 && u(b,pos+1)==208+expected,"Incorrect JPEG restart marker");
            pos+=2;
        }
    }
    static void validateEntropy(byte[] b,int start,int end,int w,int h,int components,
            int[][] comp,int[][] scan,Huff[][] tables,int interval) throws Unsafe {
        int maxH=1,maxV=1;
        for(int[] c:comp)if(c!=null){maxH=Math.max(maxH,c[0]);maxV=Math.max(maxV,c[1]);}
        int mcus=((w+8*maxH-1)/(8*maxH))*((h+8*maxV-1)/(8*maxV));
        Bits bits=new Bits(b,start,end);int restart=0;
        for(int m=0;m<mcus;m++){
            if(interval>0 && m>0 && m%interval==0){bits.restart(restart);restart=(restart+1)%8;}
            for(int[] s:scan){
                int[] c=comp[s[0]];
                int blocks=components==1?1:c[0]*c[1];
                Huff dc=tables[0][s[1]],ac=tables[1][s[2]];
                require(dc!=null && ac!=null,"Missing JPEG Huffman table");
                for(int k=0;k<blocks;k++){
                    int category=dc.decode(bits);require(category<=11,"Invalid JPEG DC category");bits.discard(category);
                    for(int i=1;i<64;){
                        int symbol=ac.decode(bits),run=symbol>>4,n=symbol&15;
                        if(symbol==0)break;
                        if(symbol==240){i+=16;require(i<=64,"Invalid JPEG zero run");continue;}
                        require(n>0 && n<=10 && i+run<64,"Invalid JPEG AC coefficient");
                        i+=run+1;bits.discard(n);
                    }
                }
            }
        }
        bits.align();require(bits.pos==end,"JPEG entropy contains extra data after all image blocks");
    }
    static Result jpeg(byte[] b) throws IOException {
        ByteArrayOutputStream out=new ByteArrayOutputStream(); out.write(b,0,2);
        MessageDigest raster=sha(); raster.update(b,0,2);
        int p=2,w=0,h=0,components=0, scan=-1, jpegRestart=0;
        boolean jfif=false,adobe=false,exif=false,hasHuff=false,hasQuant=false;
        Set<Integer> ids=new HashSet<>();
        int[][] component=new int[256][], scanTables=null; boolean[] quant=new boolean[4]; Huff[][] huff=new Huff[2][4];
        while(p<b.length) {
            require(u(b,p)==255 && p+1<b.length,"Malformed JPEG marker");
            int start=p, marker=u(b,p+1); p+=2;
            require(marker!=255 && marker!=0 && marker!=216 && marker!=217 && p+2<=b.length,"Unexpected JPEG marker");
            int len=be16(b,p);
            require(len>=2 && (long)p+len<=b.length,"Truncated JPEG segment");
            int q=p+2, end=p+len;
            boolean keep=true, structural=true;
            if(marker==0xe0){
                require(!jfif && starts(b,q,end,"JFIF\0") && end-q>=14,"Unsupported APP0 (JFXX/unknown)");
                require(u(b,q+5)==1 && u(b,q+7)<=2 && be16(b,q+8)>0 && be16(b,q+10)>0,"Malformed JFIF");
                int thumbs=3*u(b,q+12)*u(b,q+13);
                require(end-q==14+thumbs,"Malformed JFIF thumbnail");
                // Rebuild canonical JFIF without embedded thumbnail.
                out.write(255);out.write(0xe0);out.write(0);out.write(16);
                out.write(b,q,12);out.write(0);out.write(0);
                jfif=true; keep=false; structural=false;
            } else if(marker==0xe1){
                if(starts(b,q,end,EXIF)){
                    require(!exif,"Multiple EXIF blocks");
                    exifOrientation(b,q+6,end); exif=true;
                } else {
                    require(starts(b,q,end,"http://ns.adobe.com/xap/1.0/\0"),"Unknown/extended APP1");
                    String xmp=new String(b,q,end-q,StandardCharsets.UTF_8).toLowerCase(Locale.ROOT);
                    require(!xmp.contains("motionphoto") && !xmp.contains("microvideo") &&
                        !xmp.contains("gainmap") && !xmp.contains("hdrgm") && !xmp.contains("orientation"),
                        "Motion/HDR/orientation XMP is not supported");
                }
                keep=false;structural=false;
            } else if(marker==0xed) {
                checkPhotoshop(b,q,end); keep=false;structural=false;
            } else if(marker==0xfe) {
                keep=false;structural=false;
            } else if(marker==0xee){
                require(!adobe && end-q==12 && starts(b,q,end,"Adobe") && be16(b,q+5)==100 && be16(b,q+7)==0 && be16(b,q+9)==0 && u(b,q+11)<=1,
                    "Unsupported Adobe colour transform");
                adobe=true;structural=false;
            } else if(marker>=0xe0 && marker<=0xef){
                throw new Unsafe("Unknown APP segment, ICC, HDR, or multi-image JPEG");
            } else if(marker==0xc0){
                require(w==0 && end-q>=6 && u(b,q)==8,"Only 8-bit baseline JPEG is supported");
                h=be16(b,q+1);w=be16(b,q+3);size(w,h);
                components=u(b,q+5);
                require((components==1 || components==3) && end-q==6+3*components,"Unsupported JPEG colour/components");
                for(int i=0;i<components;i++){
                    int z=q+6+3*i, sampling=u(b,z+1);
                    require(ids.add(u(b,z)) && (sampling>>4)>=1 && (sampling>>4)<=4 &&
                        (sampling&15)>=1 && (sampling&15)<=4 && u(b,z+2)<=3,"Malformed JPEG component");
                    require(components!=1 || sampling==17,"Unsupported grayscale sampling");
                    component[u(b,z)]=new int[]{sampling>>4,sampling&15,u(b,z+2)};
                }
            } else if(marker==0xdb) {
                int z=q;
                while(z<end){
                    require(u(b,z)<=3 && z+65<=end,"Unsupported quantization table");quant[u(b,z++)]=true;
                    for(int i=0;i<64;i++) require(u(b,z++)!=0,"Invalid quantization table");
                }
                require(z==end && z>q,"Malformed quantization table"); hasQuant=true;
            } else if(marker==0xc4) {
                int z=q;
                while(z<end){
                    require(z+17<=end && (u(b,z)&0xec)==0,"Malformed Huffman selector");
                    int selector=u(b,z++),lengths=z; int sum=0, slots=1;
                    for(int i=0;i<16;i++){ slots=slots*2-u(b,z);require(slots>=0,"Invalid Huffman tree");sum+=u(b,z++);}
                    require(sum>0 && sum<=256 && z+sum<=end,"Malformed Huffman table");
                    huff[selector>>4][selector&15]=new Huff(b,lengths,z,sum); z+=sum;
                }
                require(z==end && z>q,"Malformed Huffman table");hasHuff=true;
            } else if(marker==0xdd) {
                require(end-q==2,"Malformed JPEG restart interval");jpegRestart=be16(b,q);
            } else if(marker==0xda){
                require(w>0 && hasQuant && hasHuff && end-q==4+2*components &&
                    u(b,q)==components,"Only one complete baseline scan is supported");
                Set<Integer> scanIds=new HashSet<>();scanTables=new int[components][3];
                int blocksPerMcu=0;
                for(int i=0;i<components;i++){
                    int id=u(b,q+1+2*i), selector=u(b,q+2+2*i);
                    require(ids.contains(id) && scanIds.add(id) && (selector&0xcc)==0,"Malformed JPEG scan component");
                    require(quant[component[id][2]],"Missing JPEG quantization table");
                    scanTables[i]=new int[]{id,selector>>4,selector&15};
                    blocksPerMcu+=component[id][0]*component[id][1];
                }
                require(blocksPerMcu<=10,"Unsupported JPEG sampling factors");
                require(u(b,end-3)==0 && u(b,end-2)==63 && u(b,end-1)==0,"Unsupported JPEG scan parameters");
                scan=end; out.write(b,start,end-start);raster.update(b,start,end-start);break;
            } else {
                throw new Unsafe("Progressive/multi-scan or unknown JPEG marker");
            }
            if(keep)out.write(b,start,end-start);
            if(keep && structural)raster.update(b,start,end-start);
            p=end;
        }
        require(scan>=0 && scan+2<b.length,"Missing JPEG scan");
        require(u(b,b.length-2)==255 && u(b,b.length-1)==217,"JPEG has no final EOI or has trailing data");
        validateEntropy(b,scan,b.length-2,w,h,components,component,scanTables,huff,jpegRestart);
        out.write(b,scan,b.length-scan);raster.update(b,scan,b.length-scan);
        return new Result(out.toByteArray(),"jpg",w,h,raster.digest());
    }
    static boolean pngDepth(int colour,int depth) {
        return switch(colour) {
            case 0 -> depth==1||depth==2||depth==4||depth==8||depth==16;
            case 2,4,6 -> depth==8||depth==16;
            case 3 -> depth==1||depth==2||depth==4||depth==8;
            default -> false;
        };
    }
    static Result png(byte[] b) throws IOException {
        ByteArrayOutputStream out=new ByteArrayOutputStream();out.write(PNG);
        MessageDigest raster=sha();
        ByteArrayOutputStream compressed=new ByteArrayOutputStream();
        int p=8,w=0,h=0,colour=-1,depth=0,palette=0;boolean data=false,dataEnded=false;
        Set<String> seen=new HashSet<>();
        while(p<b.length){
            require(p+12<=b.length,"Truncated PNG chunk");
            long l=be32(b,p);
            require(l<=MAX_BYTES && p+12L+l<=b.length,"Malformed PNG chunk length");
            int len=(int)l,q=p+8,end=q+len;
            String type=new String(b,p+4,4,StandardCharsets.US_ASCII);
            CRC32 crc=new CRC32();crc.update(b,p+4,4+len);
            require(crc.getValue()==be32(b,end),"PNG CRC mismatch");
            require(p!=8 || type.equals("IHDR"),"Missing first PNG header");
            if(data && !type.equals("IDAT"))dataEnded=true;
            boolean keep=true;
            if(!type.equals("IDAT") && !type.equals("tEXt") && !type.equals("zTXt") && !type.equals("iTXt"))
                require(seen.add(type),"Repeated PNG chunk: "+type);
            switch(type){
                case "IHDR":
                    require(len==13 && p==8,"Malformed PNG header");
                    long ww=be32(b,q),hh=be32(b,q+4);size(ww,hh);w=(int)ww;h=(int)hh;
                    depth=u(b,q+8);colour=u(b,q+9);
                    require(pngDepth(colour,depth) && u(b,q+10)==0 && u(b,q+11)==0 && u(b,q+12)==0,
                        "Unsupported PNG colour/interlacing");break;
                case "PLTE":
                    require(!data && !seen.contains("tRNS") && !seen.contains("bKGD") &&
                        colour!=0 && colour!=4 && len>0 && len<=768 && len%3==0,"Malformed PNG palette");
                    palette=len/3; require(colour!=3 || palette<=(1<<depth),"Invalid PNG palette size");break;
                case "IDAT":
                    require(!dataEnded && (colour!=3 || palette>0),"Unexpected PNG data");
                    data=true;compressed.write(b,q,len);break;
                case "IEND":
                    require(data && len==0 && end+4==b.length,"Missing PNG data or trailing bytes");
                    int channels=colour==2?3:colour==4?2:colour==6?4:1;
                    checkDeflate(compressed.toByteArray(),w,h,channels,depth,colour==3?palette:0);
                    out.write(b,p,12);raster.update(b,p,12);
                    return new Result(out.toByteArray(),"png",w,h,raster.digest());
                case "tRNS":
                    require(!data && ((colour==3 && palette>0 && len>0 && len<=palette) ||
                        (colour==0 && len==2) || (colour==2 && len==6)),"Invalid PNG transparency");
                    if(colour!=3)for(int i=0;i<len;i+=2)require(be16(b,q+i)<(1<<depth),"PNG transparency sample out of range");
                    break;
                case "gAMA":
                    require(!data && palette==0 && len==4 && be32(b,q)>0,"Malformed PNG gamma");break;
                case "cHRM":
                    require(!data && palette==0 && len==32,"Malformed PNG chromaticities");break;
                case "sRGB":
                    require(!data && palette==0 && len==1 && u(b,q)<=3,"Malformed PNG sRGB");break;
                case "pHYs":
                    require(!data && len==9 && u(b,q+8)<=1,"Malformed PNG density");break;
                case "sBIT":
                    int bits=colour==3||colour==2?3:colour==4?2:colour==6?4:1;
                    require(!data && palette==0 && len==bits,"Malformed PNG significant bits");
                    for(int i=0;i<len;i++)require(u(b,q+i)>0 && u(b,q+i)<=(colour==3?8:depth),"Invalid significant bits");
                    break;
                case "bKGD":
                    require(!data && ((colour==3 && len==1 && palette>u(b,q)) ||
                        ((colour==0 || colour==4) && len==2) ||
                        ((colour==2 || colour==6) && len==6)), "Malformed PNG background");
                    if(colour!=3)for(int i=0;i<len;i+=2)require(be16(b,q+i)<(1<<depth),"PNG background sample out of range");
                    break;
                case "eXIf":
                    exifOrientation(b,q,end);keep=false;break;
                case "iTXt": case "tEXt": case "zTXt": case "tIME":
                    keep=false;break;
                default:
                    throw new Unsafe("Unknown PNG chunk, profile, or animation: "+type);
            }
            if(keep){out.write(b,p,len+12);raster.update(b,p,len+12);}
            p=end+4;
        }
        throw new Unsafe("PNG missing IEND");
    }
    static int paeth(int left,int up,int diagonal){
        int predicted=left+up-diagonal, dl=Math.abs(predicted-left), du=Math.abs(predicted-up), dd=Math.abs(predicted-diagonal);
        return dl<=du&&dl<=dd?left:du<=dd?up:diagonal;
    }
    static void checkDeflate(byte[] data,int w,int h,int channels,int depth,int palette) throws IOException {
        int rowBytes=(int)(((long)w*channels*depth+7)/8)+1;
        long target=(long)rowBytes*h,n=0;
        Inflater inf=new Inflater();inf.setInput(data);
        try{
            byte[] buf=new byte[8192];
            byte[] prev=palette>0?new byte[rowBytes-1]:null,current=palette>0?new byte[rowBytes-1]:null;
            int filter=0;
            while(!inf.finished()){
                int count=inf.inflate(buf);
                require(count>0 || inf.finished(),"Broken PNG compression");
                require(n+count<=target,"PNG expands beyond declared dimensions");
                for(int i=0;i<count;i++){
                    int position=(int)((n+i)%rowBytes);
                    if(position==0){filter=u(buf,i);require(filter<=4,"Invalid PNG filter");}
                    else if(palette>0){
                        int k=position-1;
                        int left=k==0?0:u(current,k-1), up=u(prev,k), diag=k==0?0:u(prev,k-1);
                        int predictor=filter==0?0:filter==1?left:filter==2?up:filter==3?(left+up)/2:paeth(left,up,diag);
                        current[k]=(byte)(u(buf,i)+predictor);
                        if(position==rowBytes-1){
                            int mask=(1<<depth)-1;
                            for(int x=0;x<w;x++){
                                int bit=x*depth;
                                int index=(u(current,bit/8)>>(8-depth-(bit%8)))&mask;
                                require(index<palette,"PNG palette index out of range");
                            }
                            byte[] swap=prev;prev=current;current=swap;
                        }
                    }
                }
                n+=count;
            }
            require(n==target && inf.getRemaining()==0,"PNG data size or trailing compressed bytes mismatch");
        }catch(DataFormatException invalid){throw new Unsafe("Broken PNG compressed stream");}
        finally{inf.end();}
    }
    // Standalone synthetic-test entry point using the same source file (no Android APIs).
    public static void main(String[] args) throws Exception {
        if(args.length!=2) throw new IllegalArgumentException("input output");
        try(InputStream in=new FileInputStream(args[0])){
            Result r=clean(read(in));
            try(OutputStream os=new FileOutputStream(args[1])){ os.write(r.bytes); }
            System.out.println(r.extension+" "+r.width+"x"+r.height);
        }
    }
}
