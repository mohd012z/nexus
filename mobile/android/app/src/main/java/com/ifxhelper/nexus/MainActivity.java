package com.ifxhelper.nexus;

import android.app.Activity;
import android.app.ActivityManager;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.webkit.*;
import android.database.Cursor;
import org.json.*;
import java.io.*;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** Local asset-only UI. Single native worker; no external URL or executable tools. */
public final class MainActivity extends Activity {
    private static final String HOME="file:///android_asset/index.html";
    private static final ExecutorService WORKER=Executors.newSingleThreadExecutor();
    private static final AtomicBoolean GLOBAL_BUSY=new AtomicBoolean();
    private final AtomicBoolean cancelled=new AtomicBoolean();
    private volatile boolean closed=false, busy=false, ready=false, verified=false, picking=false;
    private volatile String phase="idle", detail="Import a GGUF to start", result="", error="", preview="";
    private volatile int percent=0, job=0, generated=0, inputTokens=0;
    private volatile boolean limited=false;
    private WebView web; private ValueCallback<Uri[]> chooser;
    private android.content.SharedPreferences prefs(){return getSharedPreferences("nexus_model",MODE_PRIVATE);}
    private File modelFile(){String id=prefs().getString("id","");return id.matches("[0-9a-f]{64}")?new File(getFilesDir(),id+".gguf"):new File(getFilesDir(),"no-model");}
    private String modelName(){return modelFile().isFile()?prefs().getString("name","GGUF"):"";}
    @Override public void onCreate(Bundle b){super.onCreate(b);getWindow().setDecorFitsSystemWindows(false);getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        android.widget.FrameLayout root=new android.widget.FrameLayout(this);root.setBackgroundColor(android.graphics.Color.rgb(16,19,24));web=new WebView(this);web.setBackgroundColor(android.graphics.Color.rgb(16,19,24));root.addView(web,new android.widget.FrameLayout.LayoutParams(-1,-1));setContentView(root);
        android.view.WindowInsetsController controller=getWindow().getInsetsController();if(controller!=null)controller.setSystemBarsAppearance(0,android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
        root.setOnApplyWindowInsetsListener((v,insets)->{int bars=android.view.WindowInsets.Type.systemBars()|android.view.WindowInsets.Type.displayCutout();android.graphics.Insets x=insets.getInsets(bars|android.view.WindowInsets.Type.ime());v.setPadding(x.left,x.top,x.right,x.bottom);boolean ime=insets.isVisible(android.view.WindowInsets.Type.ime());web.evaluateJavascript("window.nexusImeChanged && window.nexusImeChanged("+ime+")",null);return android.view.WindowInsets.CONSUMED;});root.requestApplyInsets();
        WebSettings s=web.getSettings();s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);s.setAllowFileAccess(false);s.setAllowContentAccess(true);s.setAllowFileAccessFromFileURLs(false);s.setAllowUniversalAccessFromFileURLs(false);s.setBlockNetworkLoads(true);s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);s.setJavaScriptCanOpenWindowsAutomatically(false);s.setSupportMultipleWindows(false);
        web.setWebViewClient(new WebViewClient(){@Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){return true;}@Override public boolean shouldOverrideUrlLoading(WebView v,String url){return true;}@Override public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest r){return HOME.equals(r.getUrl().toString())?null:new WebResourceResponse("text/plain","UTF-8",new ByteArrayInputStream(new byte[0]));}});
        web.addJavascriptInterface(new Bridge(),"NexusNative");
        web.setWebChromeClient(new WebChromeClient(){@Override public boolean onShowFileChooser(WebView v,ValueCallback<Uri[]> cb,FileChooserParams params){if(chooser!=null)chooser.onReceiveValue(null);chooser=cb;try{startActivityForResult(params.createIntent(),78);}catch(Exception e){chooser=null;cb.onReceiveValue(null);}return true;}});
        web.loadUrl(HOME);
    }
    private synchronized boolean claim(String p){if(closed||busy||!NativeEngine.AVAILABLE||!GLOBAL_BUSY.compareAndSet(false,true))return false;busy=true;cancelled.set(false);result="";error="";preview="";percent=0;generated=0;inputTokens=0;limited=false;job++;phase=p;detail=p;NativeEngine.begin();return true;}
    private void finish(String message){synchronized(this){detail=message;phase="idle";busy=false;GLOBAL_BUSY.set(false);}}
    private synchronized void stop(){if(busy){cancelled.set(true);NativeEngine.cancel();detail="Stopping…";}}
    private synchronized void restartNative() throws IOException {guard();NativeEngine.begin();}
    private void guard() throws IOException {if(cancelled.get()||closed)throw new IOException("CANCELLED");}
    private long availableRam(){ActivityManager.MemoryInfo i=new ActivityManager.MemoryInfo();((ActivityManager)getSystemService(ACTIVITY_SERVICE)).getMemoryInfo(i);return i.availMem;}
    private void load() throws Exception {guard();if(ready)return;loadFile(modelFile());}
    private void loadFile(File f) throws Exception {guard();if(!f.isFile())throw new IOException("IMPORT_GGUF_FIRST");phase="loading";detail="Loading model weights";if(!RuntimePolicy.modelFits(f.length(),availableRam()))throw new IOException("RAM_ADMISSION: close other apps or choose smaller GGUF");NativeEngine.load(RuntimePolicy.utf8(f.getAbsolutePath()),Math.max(1,Math.min(6,Runtime.getRuntime().availableProcessors())),RuntimePolicy.CONTEXT);guard();ready=true;verified=false;}
    private String safeError(Exception e){String s=e.getMessage();return cancelled.get()||closed?"Cancelled":s==null?"Operation failed":s.substring(0,Math.min(200,s.length()));}
    private void failed(Exception e){error=safeError(e);if(!ready||(cancelled.get()&&!phase.equals("generating")&&!phase.equals("testing"))){NativeEngine.unload();ready=false;verified=false;}}
    private void pick(){runOnUiThread(()->{if(closed||busy||picking)return;picking=true;Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");i.addCategory(Intent.CATEGORY_OPENABLE);try{startActivityForResult(i,77);}catch(Exception e){picking=false;detail="File picker unavailable";}});}
    @Override protected void onActivityResult(int req,int res,Intent data){super.onActivityResult(req,res,data);if(req==79){picking=false;if(res==RESULT_OK&&data!=null&&data.getData()!=null)inspectArtifact(data.getData());return;}if(req==78){if(chooser!=null){chooser.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(res,data));chooser=null;}return;}if(req==77){picking=false;if(res==RESULT_OK&&data!=null&&data.getData()!=null)importModel(data.getData());}}
    private void importModel(Uri uri){if(!claim("importing")){detail="Native runtime unavailable or busy";return;}WORKER.execute(()->{File tmp=new File(getFilesDir(),"model.part");String name="model.gguf";long expected=-1,n=0;try{
        try(Cursor c=getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE},null,null,null)){if(c!=null&&c.moveToFirst()){if(!c.isNull(0))name=c.getString(0);if(!c.isNull(1))expected=c.getLong(1);}}
        if(!RuntimePolicy.canStore(expected,getFilesDir().getUsableSpace()))throw new IOException("INSUFFICIENT_STORAGE");
        MessageDigest sha=MessageDigest.getInstance("SHA-256");try(InputStream in=getContentResolver().openInputStream(uri);FileOutputStream out=new FileOutputStream(tmp,false)){if(in==null)throw new IOException("FILE_UNAVAILABLE");byte[] h=in.readNBytes(24);if(h.length!=24||!RuntimePolicy.ggufMagic(h)||(h[4]!=2&&h[4]!=3)||h[5]!=0||h[6]!=0||h[7]!=0)throw new IOException("INVALID_GGUF_HEADER");out.write(h);sha.update(h);n=24;byte[] buf=new byte[1024*1024];int count;while((count=in.read(buf))!=-1){guard();if(n>Long.MAX_VALUE-count||!RuntimePolicy.canStore(count,getFilesDir().getUsableSpace()))throw new IOException("STORAGE_LIMIT");out.write(buf,0,count);sha.update(buf,0,count);n+=count;percent=expected>0?(int)Math.min(99,100*n/expected):-1;detail="Copied "+(n/1048576)+" MiB";}out.getFD().sync();}
        guard();if(expected>0&&n!=expected)throw new IOException("INCOMPLETE_COPY");StringBuilder hex=new StringBuilder();for(byte x:sha.digest())hex.append(String.format(Locale.ROOT,"%02x",x&255));String id=hex.toString();File next=new File(getFilesDir(),id+".gguf");Files.move(tmp.toPath(),next.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);if(!prefs().edit().putString("model_name_"+id,name).putString("model_status_"+id,"Stored · GGUF header verified; inference untested").commit())throw new IOException("PREFERENCES_WRITE_FAILED");NativeEngine.unload();ready=false;verified=false;try{percent=100;restartNative();loadFile(next);guard();if(!prefs().edit().putString("id",id).putString("name",name).putString("model_status_"+id,"Loaded · inference untested").commit())throw new IOException("PREFERENCES_WRITE_FAILED");finish("Model loaded · run Test AI");}catch(Exception e){NativeEngine.unload();ready=false;verified=false;String reason=safeError(e);prefs().edit().putString("model_status_"+id,"Stored · load failed: "+reason).apply();error=reason;finish("GGUF saved; cannot load: "+reason);}
        }catch(Exception e){failed(e);finish(error);}finally{tmp.delete();}});}
    private int startLoad(){if(!claim("loading"))return -1;int id=job;WORKER.execute(()->{try{load();finish("Model loaded · inference not yet verified");}catch(Exception e){failed(e);finish(error);}});return id;}
    private int startGenerate(String raw,boolean probe){if(raw==null||raw.length()>24000||!claim("preparing"))return -1;int id=job;WORKER.execute(()->{try{load();guard();JSONArray arr=new JSONArray(raw);ArrayList<byte[]> messages=new ArrayList<>();messages.add(RuntimePolicy.utf8(RuntimePolicy.SYSTEM));int total=messages.get(0).length;if(arr.length()<1||arr.length()>9||arr.length()%2!=1)throw new IOException("BAD_CHAT_HISTORY");for(int i=0;i<arr.length();i++){JSONObject m=arr.getJSONObject(i);if(!m.getString("role").equals(i%2==0?"user":"assistant"))throw new IOException("BAD_CHAT_ROLE");byte[] b=RuntimePolicy.utf8(m.getString("content"));if(b.length==0||b.length>RuntimePolicy.MAX_INPUT_BYTES||(total+=b.length)>24000)throw new IOException("INPUT_LIMIT");messages.add(b);}restartNative();guard();phase=probe?"testing":"generating";detail=probe?"Testing real inference":"Generating response";RuntimePolicy.Result r=RuntimePolicy.decode(NativeEngine.generate(messages.toArray(new byte[0][]),probe?16:RuntimePolicy.OUTPUT,probe));guard();inputTokens=r.inputTokens();generated=r.generated();limited=r.limited();if(probe&&!RuntimePolicy.probePassed(r)){verified=false;throw new IOException("PROBE_FAILED: expected exact OK");}verified=true;result=r.text();finish(probe?"PASS: exact OK":"Complete · "+generated+" tokens");}catch(Exception e){failed(e);finish(error);}});return id;}
    private int unload(){if(!claim("unloading"))return -1;int id=job;WORKER.execute(()->{NativeEngine.unload();ready=false;verified=false;finish("Model unloaded · file retained");});return id;}
    private synchronized String snapshot(){try{if(busy&&phase.equals("generating")){try{preview=RuntimePolicy.strict(NativeEngine.preview(),0);}catch(Exception ignored){/* wait for complete UTF-8 */}}return new JSONObject().put("available",NativeEngine.AVAILABLE).put("busy",busy).put("picking",picking).put("ready",ready).put("verified",verified).put("model",modelName()).put("bytes",modelFile().length()).put("job",job).put("phase",phase).put("detail",detail).put("progress",busy&&phase.equals("loading")?NativeEngine.progress():percent).put("preview",busy&&phase.equals("generating")?preview:"").put("result",result).put("error",error).put("generated",generated).put("inputTokens",inputTokens).put("limited",limited).toString();}catch(Exception e){return "{}";}}
    private static final String[] MODEL_URLS={"https://huggingface.co/Qwen/Qwen2.5-0.5B-Instruct-GGUF/resolve/main/qwen2.5-0.5b-instruct-q4_k_m.gguf","https://huggingface.co/Qwen/Qwen2.5-1.5B-Instruct-GGUF/resolve/main/qwen2.5-1.5b-instruct-q4_k_m.gguf","https://huggingface.co/Qwen/Qwen3-0.6B-GGUF/resolve/main/Qwen3-0.6B-Q8_0.gguf","https://huggingface.co/ggml-org/SmolVLM-500M-Instruct-GGUF/resolve/main/SmolVLM-500M-Instruct-Q8_0.gguf","https://huggingface.co/ggml-org/SmolVLM-500M-Instruct-GGUF/resolve/main/mmproj-SmolVLM-500M-Instruct-Q8_0.gguf"};
    private void downloadModel(int index){if(index<0||index>=MODEL_URLS.length)return;runOnUiThread(()->{if(closed)return;try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(MODEL_URLS[index])));}catch(Exception e){detail="Browser unavailable";}});}
    private void chooseInstalledModel(){runOnUiThread(()->{if(closed||busy||picking)return;File[] files=getFilesDir().listFiles((dir,name)->name.matches("[0-9a-f]{64}\\.gguf"));if(files==null||files.length==0){detail="No installed models";return;}Arrays.sort(files,Comparator.comparing(File::getName));String[] labels=new String[files.length];for(int i=0;i<files.length;i++){String id=files[i].getName().substring(0,64);labels[i]=prefs().getString("model_name_"+id,id.equals(prefs().getString("id",""))?modelName():id.substring(0,12))+" · "+(files[i].length()/1048576)+" MiB\n"+prefs().getString("model_status_"+id,"Stored · compatibility unverified");}new android.app.AlertDialog.Builder(this).setTitle("Installed GGUF models").setItems(labels,(dialog,index)->switchInstalled(files[index])).show();});}
    private void switchInstalled(File next){if(!claim("loading"))return;WORKER.execute(()->{try{String id=next.getName().substring(0,64);String name=prefs().getString("model_name_"+id,id.equals(prefs().getString("id",""))?modelName():id.substring(0,12));NativeEngine.unload();ready=false;verified=false;loadFile(next);guard();if(!prefs().edit().putString("id",id).putString("name",name).commit())throw new IOException("PREFERENCES_WRITE_FAILED");finish("Model selected · run Test AI");}catch(Exception e){failed(e);finish(error);}});}
    private volatile String artifactReport="";
    private void pickArtifact(){runOnUiThread(()->{if(closed||busy||picking)return;picking=true;Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");i.addCategory(Intent.CATEGORY_OPENABLE);try{startActivityForResult(i,79);}catch(Exception e){picking=false;artifactReport="File picker unavailable";}});}
    private void inspectArtifact(Uri uri){synchronized(this){if(closed||busy||!GLOBAL_BUSY.compareAndSet(false,true))return;busy=true;cancelled.set(false);phase="inspecting";artifactReport="Inspecting…";}WORKER.execute(()->{try{artifactReport=ArtifactInspector.inspect(getContentResolver().openInputStream(uri),()->cancelled.get()||closed);}catch(Exception e){artifactReport="Inspection failed: "+safeError(e);}finally{finish("Artifact inspection ended");}});}
    private void copyMessage(String text){if(text==null||text.isEmpty())return;runOnUiThread(()->{if(closed)return;try{android.content.ClipboardManager cm=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);cm.setPrimaryClip(android.content.ClipData.newPlainText("NEXUS message",text));android.widget.Toast.makeText(this,"Copied",android.widget.Toast.LENGTH_SHORT).show();}catch(Exception e){android.widget.Toast.makeText(this,"Copy unavailable",android.widget.Toast.LENGTH_SHORT).show();}});}
    private void shareMessage(String text){if(text==null||text.isEmpty())return;runOnUiThread(()->{if(closed)return;try{Intent share=new Intent(Intent.ACTION_SEND);share.setType("text/plain");share.putExtra(Intent.EXTRA_TEXT,text);startActivity(Intent.createChooser(share,"Share NEXUS message"));}catch(Exception e){android.widget.Toast.makeText(this,"Share unavailable",android.widget.Toast.LENGTH_SHORT).show();}});}
    public final class Bridge {
        @JavascriptInterface public void copyMessage(String text){MainActivity.this.copyMessage(text);}
        @JavascriptInterface public void shareMessage(String text){MainActivity.this.shareMessage(text);}
        @JavascriptInterface public void pickArtifact(){MainActivity.this.pickArtifact();}
        @JavascriptInterface public String artifactReport(){return MainActivity.this.artifactReport;}
        @JavascriptInterface public void chooseInstalledModel(){MainActivity.this.chooseInstalledModel();}
        @JavascriptInterface public void downloadModel(int index){MainActivity.this.downloadModel(index);}
        @JavascriptInterface public String state(){return snapshot();}
        @JavascriptInterface public void pickModel(){pick();}
        @JavascriptInterface public int loadModel(){return startLoad();}
        @JavascriptInterface public int generate(String messages,boolean probe){return startGenerate(messages,probe);}
        @JavascriptInterface public int unloadModel(){return unload();}
        @JavascriptInterface public void cancel(){stop();}
    }
    @Override protected void onDestroy(){closed=true;stop();if(chooser!=null){chooser.onReceiveValue(null);chooser=null;}if(web!=null){web.removeJavascriptInterface("NexusNative");web.destroy();}WORKER.execute(()->{if(NativeEngine.AVAILABLE&&!GLOBAL_BUSY.get())NativeEngine.unload();});super.onDestroy();}
}
