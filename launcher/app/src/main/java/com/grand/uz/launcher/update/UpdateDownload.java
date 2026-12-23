package com.grand.uz.launcher.update;

import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.grand.uz.launcher.network.ApiService;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import okhttp3.Call;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

/** A rotation must not create a second download or re-apply a patch. */
public final class UpdateDownload extends ViewModel {
    public enum Phase { DOWNLOAD, UNPACK, COMPLETE, ERROR }
    public final MutableLiveData<Phase> phase = new MutableLiveData<>();
    public final MutableLiveData<Integer> percent = new MutableLiveData<>();
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor();
    private Call call;
    public String error;

    public void resetResult() {
        if (phase.getValue()==Phase.ERROR || phase.getValue()==Phase.COMPLETE) {
            call=null;
            percent.setValue(-1);
            phase.setValue(null);
        }
    }

    public void local(android.content.ContentResolver resolver, android.net.Uri uri, File root, String nickname) {
        if (phase.getValue()!=null) return;
        phase.setValue(Phase.UNPACK);
        WORKER.execute(()->{
            File file=null;
            try {
                File dir=new File(root,"downloads");
                if(!dir.isDirectory()&&!dir.mkdirs()) throw new IOException("Papka yaratilmadi.");
                file=File.createTempFile("local", ".zip",dir);
                MessageDigest sha=MessageDigest.getInstance("SHA-256");
                try(InputStream in=resolver.openInputStream(uri); FileOutputStream out=new FileOutputStream(file)){
                    if(in==null) throw new IOException("Arxiv ochilmadi.");
                    byte[] buf=new byte[131072];long total=0;
                    for(int n;(n=in.read(buf))!=-1;){
                        if((total+=n)>786314079L) throw new IOException("Boshqa arxiv tanlandi.");
                        sha.update(buf,0,n);out.write(buf,0,n);
                    }
                }
                StringBuilder actual=new StringBuilder();
                for(byte b:sha.digest())actual.append(String.format(Locale.ROOT,"%02x",b&255));
                if(!"e12e76030b4fa790a0df14560928cceac2de947eb1121441d3b9ca316cd360cf".equals(actual.toString()))throw new IOException("GRAND UZ v20 game.zip faylini tanlang.");
                GameCache.install(file,root,20,0,nickname);
                phase.postValue(Phase.COMPLETE);
            }catch(Exception e){error=e.getMessage();phase.postValue(Phase.ERROR);}
            finally{if(file!=null)file.delete();}
        });
    }

    public void start(String url, String hash, File output, File gameRoot, int version,
                      int patchBase, String nickname) {
        if (call != null) return;
        phase.setValue(Phase.DOWNLOAD);
        call = ApiService.HTTP.newCall(new Request.Builder().url(url).build());
        WORKER.execute(() -> {
            try {
                fetch(output, hash);
                if (call.isCanceled()) return;
                if (gameRoot != null) {
                    phase.postValue(Phase.UNPACK);
                    GameCache.install(output, gameRoot, version, patchBase, nickname);
                }
                phase.postValue(Phase.COMPLETE);
            } catch (Exception e) {
                error = e.getMessage();
                output.delete();
                phase.postValue(Phase.ERROR);
            } finally {
                if (gameRoot != null) output.delete();
            }
        });
    }

    private void fetch(File output, String hash) throws Exception {
        File parent = output.getParentFile();
        if (!parent.isDirectory() && !parent.mkdirs()) throw new IOException("Papka yaratilmadi.");
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (Response response = call.execute()) {
            ResponseBody body = response.body();
            if (!response.isSuccessful() || body == null) throw new IOException("HTTP " + response.code());
            long total = body.contentLength();
            if (total > parent.getUsableSpace()) throw new IOException("Bo‘sh joy yetarli emas.");
            long received = 0;
            int last = -2;
            byte[] buffer = new byte[128 * 1024];
            try (InputStream in = body.byteStream(); FileOutputStream out = new FileOutputStream(output)) {
                int count;
                while ((count = in.read(buffer)) != -1) {
                    if (call.isCanceled()) throw new IOException("Bekor qilindi.");
                    out.write(buffer, 0, count);
                    digest.update(buffer, 0, count);
                    received += count;
                    int value = total > 0 ? (int) (received * 100 / total) : -1;
                    if (value != last) {
                        percent.postValue(value);
                        last = value;
                    }
                }
            }
            if (received == 0 || (total >= 0 && received != total)) {
                throw new IOException("Fayl to‘liq yuklanmadi.");
            }
        }
        if (hash != null && !hash.isEmpty()) {
            StringBuilder actual = new StringBuilder();
            for (byte b : digest.digest()) actual.append(String.format(Locale.ROOT, "%02x", b & 255));
            if (!hash.equalsIgnoreCase(actual.toString())) throw new IOException("SHA-256 mos kelmadi.");
        }
    }

    @Override protected void onCleared() {
        if (call != null) call.cancel();
    }
}
