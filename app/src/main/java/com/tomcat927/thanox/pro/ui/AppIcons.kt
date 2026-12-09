package com.tomcat927.thanox.pro.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.drawable.Drawable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

fun loadAppIcon(ctx: Context, pkg: String): ImageBitmap? = try {
    val d: Drawable = ctx.packageManager.getApplicationIcon(pkg)
    val w = d.intrinsicWidth.coerceIn(1, 256)
    val h = d.intrinsicHeight.coerceIn(1, 256)
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = AndroidCanvas(bmp)
    d.setBounds(0, 0, w, h)
    d.draw(c)
    bmp.asImageBitmap()
} catch (_: Throwable) {
    null
}