package io.github.cisey.exifname;
import java.io.*;
import java.nio.file.*;
import java.util.*;
final class BatchCheck {
    static void require(boolean ok){if(!ok)throw new AssertionError();}
    static Batch.Item item(Path file,String stem,String ext,byte[] digest){
        return new Batch.Item(()->Files.newInputStream(file),stem,ext,digest);
    }
    static void fails(File dir,List<Batch.Item> items,Batch.Checker checker,String needle) throws IOException {
        try {
            Batch.stage(dir,items,checker);throw new AssertionError("Expected rejection: "+needle);
        }catch(IOException|IllegalArgumentException expected){require(expected.getMessage().contains(needle));}
        require(Objects.requireNonNull(dir.list()).length==0);
    }
    public static void main(String[] args) throws Exception {
        File dir=new File(args[0]);Path jpg=Path.of(args[1]),png=Path.of(args[2]),bad=Path.of(args[3]);
        byte[] j=Cleaner.sha().digest(Files.readAllBytes(jpg)), p=Cleaner.sha().digest(Files.readAllBytes(png));
        byte[] b=Cleaner.sha().digest(Files.readAllBytes(bad));
        Batch.Item jpeg=item(jpg,"Trip_001","jpg",j), image=item(png,"Özel_002","png",p);
        List<Batch.Item> good=List.of(jpeg,image);
        fails(dir,List.of(jpeg,item(jpg,"trip_001","jpg",j)),x->{},"Duplicate");
        fails(dir,List.of(jpeg,item(png,"../escape","png",p)),x->{},"Invalid");
        fails(dir,List.of(jpeg,item(png,"Changed","png",j)),x->{},"Source changed");
        fails(dir,List.of(jpeg,item(bad,"Broken","jpg",b)),x->{},"JPEG");
        fails(dir,List.of(jpeg,item(png,"Mismatch","jpg",p)),x->{},"Source format changed");
        fails(dir,good,x->{if(x.extension.equals("png"))throw new IOException("Decode rejected");},"Decode rejected");
        require(Arrays.equals(j,Cleaner.sha().digest(Files.readAllBytes(jpg))));
        require(Arrays.equals(p,Cleaner.sha().digest(Files.readAllBytes(png))));
        File zip=Batch.stage(dir,good,x->{});
        byte[] zipped=Files.readAllBytes(zip.toPath());
        Batch.verifyCopy(zip,new ByteArrayInputStream(zipped));
        for(byte[] corrupt:List.of(Arrays.copyOf(zipped,zipped.length-1),new byte[zipped.length],Arrays.copyOf(zipped,zipped.length+1))){
            try{Batch.verifyCopy(zip,new ByteArrayInputStream(corrupt));throw new AssertionError("Bad destination passed");}
            catch(IOException expected){}
        }
        System.out.println(zip.getAbsolutePath());
    }
}
