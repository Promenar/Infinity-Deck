package com.promenar.infinity.ui.common.motion

import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.pow

/**
 * 跨端动效通用阶段枚举：灯语指示器、全局厚玻璃光场浸润与状态脉动共享，不依赖特定业务领域的生成任务模型。
 */
enum class GenerationMotionPhase {
    /** 首字到达前等待或后台准备。 */
    WAIT,
    /** 流式内容持续输出。 */
    STREAM,
    /** 外部动作或子任务执行中。 */
    TOOL,
    /** 暂停等待用户确认或操作。 */
    APPROVAL,
    /** 自动重试退避等待。 */
    RETRY,
}

/** 指示器绘制所需的最小动效读数接口，避免设计系统反向依赖聊天生成状态机。 */
interface GenerationMotionState {
    fun weight(phase: GenerationMotionPhase): Float
    fun act(time: Float): Float
}

/** 审批：1 秒一次的慢闪，亮灭各半，边缘柔和。 */
fun slowBlink(t: Float): Float {
    val f = fract(t)
    return smoothStep(0f, 0.08f, f) * (1 - smoothStep(0.5f, 0.6f, f))
}

/** 重试：0.8 秒一次的等间隔短闪。 */
fun evenBlink(t: Float): Float = if (fract(t / 0.8f) < 0.3f) 1f else 0f

/** 周期为 [period] 秒的呼吸，0..1。 */
fun breath(t: Float, period: Float): Float = 0.5f - 0.5f * cos(Tau * t / period)

/** 0→1→0 的往返。 */
fun pingPong(u: Float): Float {
    val f = fract(u)
    return if (f < 0.5f) f * 2 else 2 - f * 2
}

/** 1.1 秒一次的心跳双拍。 */
fun heartbeat(t: Float): Float {
    val f = fract(t / 1.1f)
    return exp(-((f - 0.05f) / 0.045f).pow(2)) + 0.7f * exp(-((f - 0.26f) / 0.045f).pow(2))
}

/** 流式 ACT 灯：[act] 为 0 时熄灭，越高闪得越密越快。 */
fun actOn(id: Int, time: Float, act: Float, seed: Float = 0f): Boolean {
    if (act < 0.02f) return false
    val burst = act * (0.55f + 0.45f * valueNoise(time * 2.1f + seed))
    val hz = 16 + 34 * act
    return motionHash(id * 3.3f, floor(time * hz + id * 5.1f)) < 0.08f + 0.8f * burst
}
