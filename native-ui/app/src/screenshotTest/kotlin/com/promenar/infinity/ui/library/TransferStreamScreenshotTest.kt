package com.promenar.infinity.ui.library

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import com.promenar.infinity.domain.storage.*
import com.promenar.infinity.domain.storage.RemoteTransferDirection.*
import com.promenar.infinity.domain.storage.RemoteTransferState.*
import com.promenar.infinity.ui.theme.*
import kotlin.math.roundToLong

// 仅供截图的固定队列，覆盖真实传输的进度、回执、失败和暂停状态。
private typealias Job=RemoteTransferTask
private const val MB=1048576L
private val Job.isDown get()=direction!=UPLOAD
private val Job.canPause get()=state in listOf(TRANSFERRING,PREFLIGHT,QUEUED,VERIFYING)
private val Job.speed get()=if(state==TRANSFERRING)bytesPerSecond else 0L
private fun Job.withReceipt()=copy(receipt=RemoteTransferReceipt(mountVirtualPath,remoteFullPath,bytesTotal,
    java.security.MessageDigest.getInstance("SHA-256").digest(("样例"+id+fileName).toByteArray()).joinToString(""){"%02x".format(it)},"SHA-256",id))
private fun task(i:Int,file:String,dir:RemoteTransferDirection,state:RemoteTransferState,host:String,
    remote:String,local:String,total:Int,done:Int,mb:Double=0.0):Job{
    val path="$host / $remote"
    val up=dir==UPLOAD
    val speed=(mb*MB).roundToLong()
    return Job("$i",dir,state,host,host,file,if(up)local else path,if(up)path else local,
        "/$host/$remote","/$remote/$file",null,total*MB,done*MB,speed,if(speed>0)((total-done)*MB+speed-1)/speed else null,
        RemoteOverwritePolicy.REFUSE_DIFFERING,state!=CANCELLED,null,null,if(state==FAILED)"连接中断" else null,null,i.toLong(),i.toLong()).let{if(state==SUCCEEDED)it.withReceipt() else it}
}
private fun seed()=listOf(
    task(1,"极光延时 · 4K.mov",DOWNLOAD,TRANSFERRING,"北辰","影像","本机",8192,5560,36.8),
    task(2,"展厅渲染源文件.zip",UPLOAD,TRANSFERRING,"星港","设计","本机",4608,1792,12.4),
    task(3,"空间录音.wav",DOWNLOAD,VERIFYING,"北辰","录音","本机",368,368),
    task(4,"镜头素材包.tar",UPLOAD,PAUSED,"星港","影像","本机",3136,1344),
    task(5,"海岸线航拍.mp4",DOWNLOAD,FAILED,"北辰","影像","本机",2048,1408),
    task(6,"空间提案.pdf",UPLOAD,SUCCEEDED,"星港","提案","本机",52,52),
    task(7,"封面效果图.png",PREVIEW_CACHE,SUCCEEDED,"星港","设计","预览缓存",16,16),
    task(8,"素材清单.xlsx",DOWNLOAD,SUCCEEDED,"北辰","资料","本机",2,2),
    task(9,"旧版施工图.zip",UPLOAD,CANCELLED,"星港","归档","本机",624,140))
private data class Sample(val down:Long,val up:Long)
private fun flows(list:List<Job>)=Sample(list.sumOf{if(it.isDown)it.speed else 0L},list.sumOf{if(!it.isDown)it.speed else 0L})
private fun track(end:Long,raw:List<Int>)=List(61){i->
    val t=i/60.0*raw.lastIndex
    val k=t.toInt().coerceAtMost(raw.size-2)
    val a=t-k
    (end*((raw[k]+(raw[k+1]-raw[k])*a*a*(3-2*a))/raw.last())).roundToLong()
}
private fun history(s:Sample):List<Sample>{
    val a=track(s.down,listOf(8,14,12,22,20,31,42,39,44,29,25,16,18,28,24,30,39,51,48,36,40,32,31,38,37))
    val b=track(s.up,listOf(4,6,8,14,11,9,13,8,9,12,18,28,26,19,21,12,10,8,13,16,23,19,10,9,12))
    return a.zip(b,::Sample)
}

@Composable
private fun TransfersPreview(
    dark: Boolean = true, silver: Boolean = true, black: Boolean = false,
    empty: Boolean = false, samples: Int = 60, unknown: Boolean = false,
) {
    val tasks = if (empty) emptyList() else seed().map {
        if (unknown) it.copy(bytesTotal = -1, bytesTransferred = 0, state = PREFLIGHT, bytesPerSecond = 0) else it
    }
    val history = if (empty || unknown) emptyList() else history(flows(tasks)).takeLast(samples)
        .mapIndexed { i, sample -> TransferRate(i.toLong(), sample.down, sample.up) }
    InfinityTheme(preferences = InfinityThemePreferences(
        mode = if (dark) InfinityThemeMode.DARK else InfinityThemeMode.LIGHT,
        appearance = if (silver) InfinityAppearance.SILVER else InfinityAppearance.CLASSIC,
        pureBlack = black,
    )) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            TransferPageContent(LibraryLeading.Back {}, null, tasks, history) {}
        }
    }
}

@PreviewTest
@Preview(name = "Dark", widthDp = 390, heightDp = 844, locale = "zh-rCN", fontScale = 1.0f)
@Composable
fun transferStreamDark() = TransfersPreview()

@PreviewTest
@Preview(name = "Light", widthDp = 390, heightDp = 844, locale = "zh-rCN", fontScale = 1.0f)
@Composable
fun transferStreamLight() = TransfersPreview(dark = false)

@PreviewTest
@Preview(name = "Classic", widthDp = 390, heightDp = 844, locale = "zh-rCN", fontScale = 1.0f)
@Composable
fun transferStreamClassic() = TransfersPreview(silver = false, black = true)

@PreviewTest
@Preview(name = "Large", widthDp = 340, heightDp = 800, locale = "zh-rCN", fontScale = 1.3f)
@Composable
fun transferStreamLarge() = TransfersPreview()

@PreviewTest
@Preview(name = "Fold", widthDp = 840, heightDp = 896, locale = "zh-rCN", fontScale = 1.0f)
@Composable
fun transferStreamFold() = TransfersPreview()

@PreviewTest
@Preview(name = "Pane", widthDp = 464, heightDp = 896, locale = "zh-rCN", fontScale = 1.0f)
@Composable
fun transferStreamPane() = TransfersPreview(dark = false)

@PreviewTest
@Preview(name = "English", widthDp = 380, heightDp = 840, locale = "en", fontScale = 1.0f)
@Composable
fun transferStreamEnglish() = TransfersPreview(silver = false, dark = false)

@PreviewTest
@Preview(name = "Empty", widthDp = 390, heightDp = 844, locale = "zh-rCN", fontScale = 1.0f)
@Composable
fun transferStreamEmpty() = TransfersPreview(empty = true)

@PreviewTest
@Preview(name = "Recent", widthDp = 390, heightDp = 844, locale = "zh-rCN", fontScale = 1.0f)
@Composable
fun transferStreamRecent() = TransfersPreview(samples = 9)

@PreviewTest
@Preview(name = "Unknown", widthDp = 320, heightDp = 800, locale = "en", fontScale = 1.2f)
@Composable
fun transferStreamUnknown() = TransfersPreview(unknown = true)

@PreviewTest
@Preview(name = "Queue", widthDp = 390, heightDp = 1680, locale = "zh-rCN", fontScale = 1.0f)
@Composable
fun transferStreamQueue() = TransfersPreview()
