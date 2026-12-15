package com.hlhaya.porta;

import android.graphics.*;
import android.media.ExifInterface;
import android.view.View;
import android.widget.*;
import java.io.*;
import java.util.Base64;

/** 只保留一张处理后的图片。原始文件和 EXIF 都不进入请求或聊天库。 */
final class PhotoAttachment {
    private final Bitmap preview;
    final String url;

    private PhotoAttachment(Bitmap bitmap,byte[] jpeg) {
        int edge=Math.max(bitmap.getWidth(),bitmap.getHeight());
        float scale=Math.min(1f,144f/edge);
        preview=resize(bitmap,scale);
        url="data:image/jpeg;base64,"+Base64.getEncoder().encodeToString(jpeg);
    }
    private static Bitmap resize(Bitmap b,float factor) {
        return Bitmap.createScaledBitmap(b,Math.max(1,Math.round(b.getWidth()*factor)),
                Math.max(1,Math.round(b.getHeight()*factor)),true);
    }
    static PhotoAttachment read(InputStream in) throws IOException {
        byte[] bytes=ChatFiles.bytes(in,12*1024*1024);
        BitmapFactory.Options opts=new BitmapFactory.Options();
        opts.inJustDecodeBounds=true;
        BitmapFactory.decodeByteArray(bytes,0,bytes.length,opts);
        int w=opts.outWidth,h=opts.outHeight;
        if(w<=0 || h<=0 || (long)w*h>64000000 || Math.max(w,h)>32768) throw new IOException();
        opts.inJustDecodeBounds=false;
        opts.inSampleSize=1;
        while(Math.max(w,h)/opts.inSampleSize>2048) opts.inSampleSize*=2;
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
        int edge=Math.max(image.getWidth(),image.getHeight());
        if(edge>1600) transform.postScale(1600f/edge,1600f/edge);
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
        if(!fixed.compress(Bitmap.CompressFormat.JPEG,84,out) || out.size()>2097152) throw new IOException();
        PhotoAttachment photo=new PhotoAttachment(fixed,out.toByteArray());
        if(fixed!=photo.preview) fixed.recycle();
        return photo;
    }

    void show(Ui u,LinearLayout slot,Runnable remove) {
        slot.removeAllViews();
        slot.setBackground(u.card(u.SURFACE,16,u.dark?u.LINE:u.LINE_SOFT));
        slot.setPadding(u.dp(10),u.dp(8),u.dp(6),u.dp(8));
        LinearLayout.LayoutParams lp=(LinearLayout.LayoutParams)slot.getLayoutParams();
        if(lp!=null) lp.bottomMargin=u.dp(8);
        ImageView thumb=new ImageView(u);
        thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
        thumb.setImageBitmap(preview);
        thumb.setBackground(u.card(u.PAPER_ALT,11,0));
        thumb.setClipToOutline(true);
        thumb.setContentDescription("待发送图片");
        u.place(slot,thumb,44,44,0);
        LinearLayout copy=u.stack(false);
        copy.setPadding(u.dp(11),0,u.dp(6),0);
        copy.addView(u.single("待发送图片",13.5f,u.INK));
        u.gap(copy,2);
        TextView sub=u.single("仅随这条消息发送，请输入问题",12,u.MUTE);
        sub.setTypeface(android.graphics.Typeface.DEFAULT);
        copy.addView(sub);
        u.place(slot,copy,0,-2,1);
        u.place(slot,u.action("cross","移除",u.MUTE,17,()->{
            slot.removeAllViews();
            slot.setBackground(null);
            slot.setPadding(0,0,0,0);
            slot.setVisibility(View.GONE);
            remove.run();
        }),40,40,0);
        slot.setVisibility(View.VISIBLE);
    }
}
