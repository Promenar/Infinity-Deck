package com.promenar.infinity.data.export

import android.content.Context
import java.io.InputStream

/** Android 端离线资产读取：本模块 `assets/` 随 AAR 合并进宿主 APK，经 `Context.assets` 读取。 */
fun ExportOfflineAssets.forContext(context: Context): ExportAssets {
    val app = context.applicationContext
    return ExportAssets { path -> openAndroid(app, path).use { it.readBytes() } }
}

/** 打开单个离线资产流；路径先经 [ExportOfflineAssets.normalize] 校验，拒绝越界访问其它资产。 */
fun ExportOfflineAssets.openAndroid(context: Context, path: String): InputStream =
    context.assets.open(normalize(path))
