package io.github.cisey.exifname;

import android.app.*;
import android.content.*;
import android.content.res.ColorStateList;
import android.database.Cursor;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.OpenableColumns;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.zip.*;

public final class MainActivity extends Activity {
    private static final int PICK=100, SAVE=101, MAX_FILES=20;
    private static final long BATCH_LIMIT=120L*1024*1024;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final ArrayList<Row> rows=new ArrayList<>();
    private LinearLayout root, list;
    private TextView status;
    private EditText prefix;
    private Button pick, export, original, sequence, random;
    private File pendingZip;
    private boolean busy=false;
    private boolean dark;
    private int bg, surface, fg, muted, accent, border, onAccent;
    private static class Row {
        Uri uri; String original,ext,error="",name;
        Bitmap thumb; byte[] sourceDigest; EditText editor;
        Row(Uri uri){this.uri=uri;}
    }
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        File[] stale=getCacheDir().listFiles((dir,name)->name.startsWith("exifname-")&&name.endsWith(".zip"));
        if(stale!=null)for(File f:stale)f.delete();
        dark=(getResources().getConfiguration().uiMode&0x30)==0x20;
        bg=dark?0xff151d1a:0xfff3f5f0;
        surface=dark?0xff202b26:0xffffffff;
        fg=dark?0xffe9f2ed:0xff21332a;
        muted=dark?0xffb1c1b7:0xff52665a;
        accent=dark?0xff7ed8b2:0xff17654f;
        onAccent=dark?0xff132b20:0xffffffff;
        border=dark?0xff43564b:0xffc8d4cd;
        getWindow().setStatusBarColor(bg);
        getWindow().setNavigationBarColor(bg);
        getWindow().getDecorView().setSystemUiVisibility(dark?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(bg);
        if(Build.VERSION.SDK_INT>=35) scroll.setOnApplyWindowInsetsListener((v,insets)->{
            android.graphics.Insets bars=insets.getInsets(WindowInsets.Type.systemBars());
            v.setPadding(bars.left,bars.top,bars.right,bars.bottom); return insets;
        });
        root=new LinearLayout(this);root.setOrientation(1);root.setPadding(d(16),d(14),d(16),d(20));scroll.addView(root);
        TextView title=text("ExifName",28,fg);title.setTypeface(null,Typeface.BOLD);root.addView(title);
        root.addView(text("Offline photo privacy • Native pilot",14,muted));
        pick=button("Choose photos",true);add(root,pick,10);
        pick.setOnClickListener(v->choose());
        TextView limits=text("JPEG (baseline) / PNG • 1–20 images • 20 MiB per file • 16 MP each. Originals are read-only.",13,muted);add(root,limits,6);
        TextView naming=text("Output filenames",18,fg);naming.setTypeface(null,Typeface.BOLD);add(root,naming,18);
        original=button("Original + _clean",false);add(root,original,6);
        original.setOnClickListener(v->rename(0));
        prefix=new EditText(this);prefix.setSingleLine(true);prefix.setHint("Custom prefix (e.g. trip)");prefix.setTextColor(fg);prefix.setHintTextColor(muted);prefix.setBackground(shape(surface,border));prefix.setPadding(d(12),d(8),d(12),d(8));
        prefix.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS|android.text.InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
        add(root,prefix,6);
        sequence=button("Prefix + sequence",false);add(root,sequence,4);sequence.setOnClickListener(v->rename(1));
        random=button("Random names",false);add(root,random,6);random.setOnClickListener(v->rename(2));
        list=new LinearLayout(this);list.setOrientation(1);add(root,list,12);
        status=text("Choose photos to begin.",14,muted);add(root,status,10);
        export=button("Verify and save ZIP",true);add(root,export,8);export.setOnClickListener(v->prepareZip());
        add(root,text("No upload, tracking or image re-encoding. Only verified files are exported. Rotated EXIF, ICC profiles, motion/HDR, interlaced PNG and unsupported or malformed files are refused. Pixel-hidden information is not removed. Use a non-identifying output name.",13,muted),12);
        setContentView(scroll);updateButtons();
    }
    int d(int dp){return Math.round(dp*getResources().getDisplayMetrics().density);}
    private GradientDrawable shape(int fill,int line){
        GradientDrawable gd=new GradientDrawable();gd.setColor(fill);gd.setCornerRadius(d(12));gd.setStroke(d(1),line);return gd;
    }
    private TextView text(String t,int sp,int c){TextView v=new TextView(this);v.setText(t);v.setTextSize(sp);v.setTextColor(c);v.setBreakStrategy(0);return v;}
    private Button button(String t,boolean primary){
        Button b=new Button(this);b.setText(t);b.setAllCaps(false);b.setTextSize(16);b.setMinHeight(d(48));
        b.setTextColor(primary?onAccent:fg);b.setBackgroundTintList(ColorStateList.valueOf(primary?accent:surface));return b;
    }
    private void add(LinearLayout target,View v,int top){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=d(top);target.addView(v,p);
    }
    private void setStatus(String s){status.setText(s);}
    private void updateButtons(){
        boolean has=!rows.isEmpty(), valid=has;
        for(Row r:rows)valid&=r.error.isEmpty() && r.ext!=null;
        pick.setEnabled(!busy);export.setEnabled(!busy&&valid);original.setEnabled(!busy&&has);
        sequence.setEnabled(!busy&&has);random.setEnabled(!busy&&has);prefix.setEnabled(!busy);
        for(Row r:rows)if(r.editor!=null)r.editor.setEnabled(!busy && r.error.isEmpty());
    }
    private void choose(){
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.setType("image/*");i.addCategory(Intent.CATEGORY_OPENABLE);
        i.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"image/jpeg","image/png"});
        i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try{startActivityForResult(i,PICK);}catch(ActivityNotFoundException e){setStatus("No document picker available.");}
    }
    private String displayName(Uri uri){
        try(Cursor c=getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){
            if(c!=null && c.moveToFirst() && !c.isNull(0))return c.getString(0);
        }catch(RuntimeException ignored){}
        return "photo";
    }
    private byte[] readUri(Uri uri) throws IOException{
        try(InputStream in=getContentResolver().openInputStream(uri)){
            if(in==null)throw new IOException("Cannot read file");
            return Cleaner.read(in);
        }
    }
    private Bitmap preview(byte[] bytes,Cleaner.Result r) throws IOException {
        BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;
        BitmapFactory.decodeByteArray(bytes,0,bytes.length,o);
        if(o.outWidth!=r.width || o.outHeight!=r.height)throw new IOException("Image dimensions not independently decoded");
        int sample=1;
        while(Math.max(r.width,r.height)/sample>384)sample*=2;
        o.inJustDecodeBounds=false;o.inSampleSize=sample;
        Bitmap result=BitmapFactory.decodeByteArray(bytes,0,bytes.length,o);
        if(result==null)throw new IOException("Image could not be decoded");
        return result;
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==PICK && result==RESULT_OK && data!=null){
            LinkedHashSet<Uri> uris=new LinkedHashSet<>();
            ClipData clips=data.getClipData();
            if(clips!=null)for(int i=0;i<clips.getItemCount();i++) if(clips.getItemAt(i).getUri()!=null)uris.add(clips.getItemAt(i).getUri());
            if(data.getData()!=null)uris.add(data.getData());
            if(uris.isEmpty()||uris.size()>MAX_FILES){setStatus("Select 1–20 photos; current selection unchanged.");return;}
            busy=true;updateButtons();setStatus("Checking "+uris.size()+" files...");
            worker.execute(()->{
                ArrayList<Row> next=new ArrayList<>();long total=0;int index=0;
                for(Uri uri:uris){
                    Row row=new Row(uri);row.original=displayName(uri);
                    row.name=Names.originalStem(row.original,++index);
                    try{
                        byte[] source=readUri(uri);total+=source.length;
                        if(total>BATCH_LIMIT)throw new IOException("Batch exceeds 120 MiB");
                        Cleaner.Result cleaned=Cleaner.clean(source);
                        row.ext=cleaned.extension;row.thumb=preview(cleaned.bytes,cleaned);row.sourceDigest=Cleaner.sha().digest(source);
                    }catch(IOException | RuntimeException e){row.error=reason(e);}
                    next.add(row);
                }
                runOnUiThread(()->{
                    if(isDestroyed())return;
                    rows.clear();rows.addAll(next);busy=false;renderRows();
                    int bad=0;for(Row r:rows)if(!r.error.isEmpty())bad++;
                    setStatus(bad==0?rows.size()+" files passed initial checks. Edit names then save a verified ZIP.":
                        bad+" rejected. Choose a new batch excluding unsupported files.");
                    updateButtons();
                });
            });
        }
        if(request==SAVE){
            File snapshot=pendingZip;pendingZip=null;
            if(snapshot==null){busy=false;setStatus("Prepared ZIP expired. Verify and save again.");updateButtons();return;}
            if(result!=RESULT_OK||data==null||data.getData()==null){snapshot.delete();busy=false;setStatus("Save cancelled; originals unchanged.");updateButtons();return;}
            Uri output=data.getData();
            for(Row row:rows)if(output.equals(row.uri)){
                snapshot.delete();busy=false;setStatus("Refused source document as output. Originals unchanged.");updateButtons();return;
            }
            worker.execute(()->{
                String msg;
                // ACTION_CREATE_DOCUMENT returns a newly created document, not a selected source.
                boolean success=false;
                try(InputStream in=new FileInputStream(snapshot);
                    OutputStream out=getContentResolver().openOutputStream(output,"w")){
                    if(out==null)throw new IOException("Cannot write output");
                    byte[] buffer=new byte[8192];int n;while((n=in.read(buffer))!=-1)out.write(buffer,0,n);
                    success=true;
                }catch(IOException|RuntimeException e){success=false;}
                if(success)msg="Verified ZIP saved. Originals unchanged.";
                else msg="Could not finish saving the ZIP. The destination may contain an incomplete file; discard it manually.";
                snapshot.delete();
                String finalMsg=msg;
                runOnUiThread(()->{if(!isDestroyed()){busy=false;setStatus(finalMsg);updateButtons();}});
            });
        }
    }
    private static String reason(Exception e){
        return e instanceof Cleaner.Unsafe ? e.getMessage():e instanceof IOException && e.getMessage()!=null ? e.getMessage():"Cannot access or decode file";
    }
    private void renderRows(){
        list.removeAllViews();
        for(Row row:rows){
            LinearLayout card=new LinearLayout(this);card.setOrientation(1);card.setBackground(shape(surface,border));
            card.setPadding(d(10),d(10),d(10),d(10));add(list,card,8);
            LinearLayout top=new LinearLayout(this);top.setOrientation(0);top.setGravity(Gravity.CENTER_VERTICAL);
            if(row.thumb!=null){
                ImageView img=new ImageView(this);img.setImageBitmap(row.thumb);img.setScaleType(ImageView.ScaleType.CENTER_CROP);
                img.setContentDescription("Preview of selected photo");LinearLayout.LayoutParams ip=new LinearLayout.LayoutParams(d(62),d(62));ip.rightMargin=d(8);top.addView(img,ip);
            }
            TextView source=text(row.original,15,fg);
            source.setMaxLines(2);source.setEllipsize(android.text.TextUtils.TruncateAt.END);
            top.addView(source,new LinearLayout.LayoutParams(0,-2,1));card.addView(top);
            if(!row.error.isEmpty()){add(card,text("Rejected: "+row.error,14,muted),4);continue;}
            LinearLayout nameLine=new LinearLayout(this);nameLine.setOrientation(0);nameLine.setGravity(Gravity.CENTER_VERTICAL);
            row.editor=new EditText(this);row.editor.setText(row.name);row.editor.setSingleLine(true);
            row.editor.setTextColor(fg);row.editor.setBackgroundTintList(ColorStateList.valueOf(accent));
            row.editor.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS|android.text.InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
            row.editor.setContentDescription("Output filename for "+row.original);
            nameLine.addView(row.editor,new LinearLayout.LayoutParams(0,-2,1));
            nameLine.addView(text("."+row.ext,14,muted));card.addView(nameLine);
        }
    }
    private void rename(int mode){
        String custom=prefix.getText().toString();
        if(mode==1 && !Names.validStem(custom)){setStatus("Enter a valid custom prefix.");return;}
        int n=0;
        for(Row r:rows){
            int i=++n;
            r.name=mode==0?Names.originalStem(r.original,i):mode==1?Names.sequence(custom,i):Names.random();
            if(r.editor!=null)r.editor.setText(r.name);
        }
        setStatus("Review output names; each may be edited.");
    }
    private void prepareZip(){
        if(busy || rows.isEmpty())return;
        ArrayList<Row> selected=new ArrayList<>(rows);
        ArrayList<String> names=new ArrayList<>(),extensions=new ArrayList<>();
        for(Row row:selected){row.name=row.editor.getText().toString(); names.add(row.name);extensions.add(row.ext);}
        try{Names.validateAll(names,extensions);}catch(IllegalArgumentException ex){setStatus(ex.getMessage());return;}
        busy=true;updateButtons();setStatus("Verifying all files before ZIP creation...");
        worker.execute(()->{
            File tmp=null;String failure="";
            try{
                tmp=File.createTempFile("exifname-", ".zip", getCacheDir());
                try(ZipOutputStream zip=new ZipOutputStream(new BufferedOutputStream(new FileOutputStream(tmp)))){
                    long total=0;
                    for(int i=0;i<selected.size();i++){
                        Row row=selected.get(i);byte[] source=readUri(row.uri);total+=source.length;
                        if(total>BATCH_LIMIT)throw new IOException("Batch exceeds 120 MiB");
                        if(!Arrays.equals(row.sourceDigest,Cleaner.sha().digest(source)))throw new IOException("Source changed; select again.");
                        Cleaner.Result cleaned=Cleaner.clean(source);
                        if(!cleaned.extension.equals(extensions.get(i)))throw new IOException("Source format changed; select again.");
                        Bitmap check=preview(cleaned.bytes,cleaned);check.recycle();
                        String output=names.get(i)+"."+cleaned.extension;
                        CRC32 crc=new CRC32();crc.update(cleaned.bytes);
                        ZipEntry entry=new ZipEntry(output);entry.setMethod(ZipEntry.STORED);
                        entry.setSize(cleaned.bytes.length);entry.setCompressedSize(cleaned.bytes.length);entry.setCrc(crc.getValue());
                        // Fixed neutral time instead of copying source timestamps.
                        Calendar neutral=Calendar.getInstance();neutral.clear();neutral.set(2000,Calendar.JANUARY,1,0,0,0);
                        entry.setTime(neutral.getTimeInMillis());
                        zip.putNextEntry(entry);zip.write(cleaned.bytes);zip.closeEntry();
                    }
                }
            }catch(IOException|RuntimeException e){failure="Nothing exported: "+reason(e);}
            File file=tmp;String err=failure;
            runOnUiThread(()->{
                if(isDestroyed()){if(file!=null)file.delete();return;}
                if(!err.isEmpty()||file==null){if(file!=null)file.delete();busy=false;setStatus(err);updateButtons();return;}
                pendingZip=file;setStatus("All files verified. Choose where to save the new ZIP.");
                Intent intent=new Intent(Intent.ACTION_CREATE_DOCUMENT);intent.setType("application/zip");
                intent.addCategory(Intent.CATEGORY_OPENABLE);intent.putExtra(Intent.EXTRA_TITLE,"ExifName-clean.zip");
                try{startActivityForResult(intent,SAVE);}catch(ActivityNotFoundException e){
                    file.delete();pendingZip=null;busy=false;setStatus("No ZIP save provider available.");updateButtons();
                }
            });
        });
    }
    @Override protected void onDestroy(){
        worker.shutdown();
        if(pendingZip!=null){pendingZip.delete();pendingZip=null;}
        super.onDestroy();
    }
}
