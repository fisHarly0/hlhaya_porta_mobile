package com.hlhaya.porta;

import android.graphics.*;
import android.media.ExifInterface;


import java.io.*;
import java.util.Base64;

/** 只保留一张处理后的图片。原始文件和 EXIF 都不进入请求或聊天库。 */
final class PhotoData {
    final Bitmap preview;
    final byte[] jpeg;
    final String url;

    private PhotoData(Bitmap bitmap,byte[] jpeg) {
        int edge=Math.max(bitmap.getWidth(),bitmap.getHeight());
        float scale=Math.min(1f,360f/edge);
        Bitmap scaled=resize(bitmap,scale);
        if(scaled==bitmap) {
            Bitmap.Config cfg=bitmap.getConfig()!=null?bitmap.getConfig():Bitmap.Config.ARGB_8888;
            Bitmap copy=bitmap.copy(cfg,false);
            preview=copy!=null?copy:scaled;
        } else {
            preview=scaled;
        }
        this.jpeg=jpeg;
        url="data:image/jpeg;base64,"+Base64.getEncoder().encodeToString(jpeg);
    }
    private static Bitmap resize(Bitmap b,float factor) {
        return Bitmap.createScaledBitmap(b,Math.max(1,Math.round(b.getWidth()*factor)),
                Math.max(1,Math.round(b.getHeight()*factor)),true);
    }
    static PhotoData read(InputStream in) throws IOException {
        return read(in,false);
    }
    static PhotoData read(InputStream in,boolean compact) throws IOException {
        byte[] bytes=bytes(in,12*1024*1024);
        BitmapFactory.Options opts=new BitmapFactory.Options();
        opts.inJustDecodeBounds=true;
        BitmapFactory.decodeByteArray(bytes,0,bytes.length,opts);
        int w=opts.outWidth,h=opts.outHeight;
        if(w<=0 || h<=0 || (long)w*h>64000000 || Math.max(w,h)>32768) throw new IOException();
        opts.inJustDecodeBounds=false;
        opts.inSampleSize=1;
        int sampleCap=compact?1600:2048;
        while(Math.max(w,h)/opts.inSampleSize>sampleCap) opts.inSampleSize*=2;
        Bitmap image=BitmapFactory.decodeByteArray(bytes,0,bytes.length,opts);
        if(image==null) throw new IOException();
        int orientation=new ExifInterface(new ByteArrayInputStream(bytes))
                .getAttributeInt(ExifInterface.TAG_ORIENTATION,1);
        Matrix transform=new Matrix();
        switch(orientation) {
            case 2: transform.setScale(-1,1); break;
            case 3: transform.setRotate(180); break;
            case 4: transform.setScale(1,-1); break;
            case 5: transform.setRotate(90); transform.postScale(-1,1); break;
            case 6: transform.setRotate(90); break;
            case 7: transform.setRotate(90); transform.postScale(1,-1); break;
            case 8: transform.setRotate(270); break;
        }
        int edge=Math.max(image.getWidth(),image.getHeight()), maxEdge=compact?1280:1600;
        if(edge>maxEdge) transform.postScale((float)maxEdge/edge,(float)maxEdge/edge);
        Bitmap fixed=Bitmap.createBitmap(image,0,0,image.getWidth(),image.getHeight(),transform,true);
        if(fixed!=image) image.recycle();
        if(fixed.hasAlpha()) {
            Bitmap white=Bitmap.createBitmap(fixed.getWidth(),fixed.getHeight(),Bitmap.Config.ARGB_8888);
            Canvas canvas=new Canvas(white);
            canvas.drawColor(Color.WHITE);
            canvas.drawBitmap(fixed,0,0,null);
            fixed.recycle();
            fixed=white;
        }
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        boolean ok=fixed.compress(Bitmap.CompressFormat.JPEG,compact?76:84,out);
        if(ok && out.size()>2097152) {
            out.reset();
            ok=fixed.compress(Bitmap.CompressFormat.JPEG,68,out);
        }
        if(!ok || out.size()>2097152) {
            fixed.recycle();
            throw new IOException();
        }
        PhotoData photo=new PhotoData(fixed,out.toByteArray());
        if(fixed!=photo.preview) fixed.recycle();
        return photo;
    }

    static PhotoData fromBitmap(Bitmap src) throws IOException {
        return fromOwnedBitmap(src,false);
    }

    static PhotoData fromOwnedBitmap(Bitmap src,boolean recycleSrc) throws IOException {
        if(src==null || src.isRecycled() || src.getWidth()<=0 || src.getHeight()<=0) throw new IOException("empty bitmap");
        Bitmap fixed=null;
        boolean owned=false;
        try {
            int edge=Math.max(src.getWidth(),src.getHeight());
            Matrix m=new Matrix();
            if(edge>1600) m.postScale(1600f/edge,1600f/edge);
            fixed=Bitmap.createBitmap(src,0,0,src.getWidth(),src.getHeight(),m,true);
            owned=fixed!=src;
            if(fixed.hasAlpha()) {
                Bitmap white=Bitmap.createBitmap(fixed.getWidth(),fixed.getHeight(),Bitmap.Config.ARGB_8888);
                Canvas canvas=new Canvas(white);
                canvas.drawColor(Color.WHITE);
                canvas.drawBitmap(fixed,0,0,null);
                if(owned) fixed.recycle();
                fixed=white; owned=true;
            }
            ByteArrayOutputStream out=new ByteArrayOutputStream();
            if(!fixed.compress(Bitmap.CompressFormat.JPEG,84,out) || out.size()>2097152) {
                throw new IOException("bitmap encode limit");
            }
            PhotoData photo=new PhotoData(fixed,out.toByteArray());
            if(owned && fixed!=photo.preview) { fixed.recycle(); fixed=null; }
            if(recycleSrc && src!=photo.preview && !src.isRecycled()) src.recycle();
            return photo;
        } catch(IOException | RuntimeException err) {
            if(owned && fixed!=null && !fixed.isRecycled()) fixed.recycle();
            if(recycleSrc && !src.isRecycled()) src.recycle();
            throw err;
        }
    }

    static byte[] bytes(InputStream stream,int limit) throws IOException {
        ByteArrayOutputStream data=new ByteArrayOutputStream();
        byte[] block=new byte[4096];
        for(int n;(n=stream.read(block))!=-1;) {
            if(data.size()+n>limit) throw new IOException();
            data.write(block,0,n);
        }
        return data.toByteArray();
    }
}
