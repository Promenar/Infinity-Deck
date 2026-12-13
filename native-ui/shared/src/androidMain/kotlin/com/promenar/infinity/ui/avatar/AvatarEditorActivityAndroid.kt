package com.promenar.infinity.ui.avatar

import android.app.Activity
import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.core.content.IntentCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.ui.theme.InfinityTheme
import com.promenar.infinity.util.LocaleHelper

/**
 * 应用内头像编辑器：圆形取景、实时预览、缩放旋转镜像，输出 512×512 JPEG 到调用方给定的位置。
 * 启动与结果合同见 [AvatarEditorContract]。
 */
class AvatarEditorActivity : ComponentActivity() {
    private val viewModel: AvatarEditorViewModel by viewModels {
        viewModelFactory { initializer { createAndroidAvatarEditorViewModel(application, createSavedStateHandle()) } }
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.applyLanguage(newBase, LocaleHelper.getSavedLanguage(newBase)))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val source = intent?.data
        val destination = intent?.let {
            IntentCompat.getParcelableExtra(it, AvatarEditorContract.EXTRA_DESTINATION, Uri::class.java)
        }
        if (source == null || destination == null) {
            setResult(AvatarEditorContract.RESULT_FAILED, destination?.let { AvatarEditorContract.resultIntent(it) })
            finish()
            return
        }
        // 返回手势与关闭按钮都按取消处理，结果里带回输出位置供调用方清理。
        setResult(Activity.RESULT_CANCELED, AvatarEditorContract.resultIntent(destination))
        viewModel.start(source)
        val themeStore = (application as InfinityApplication).themePreferenceStore
        setContent {
            val preferences by themeStore.state.collectAsStateWithLifecycle()
            InfinityTheme(preferences = preferences) {
                val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
                    if (uri != null) viewModel.replace(uri)
                }
                val finishWithCode: (Int) -> Unit = { resultCode ->
                    setResult(resultCode, AvatarEditorContract.resultIntent(destination))
                    finish()
                }
                AvatarEditorRoute(
                    viewModel = viewModel,
                    destination = destination,
                    onPickReplacement = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    onSaved = { finishWithCode(Activity.RESULT_OK) },
                    onFailed = { finishWithCode(AvatarEditorContract.RESULT_FAILED) },
                    onCancelled = { finishWithCode(Activity.RESULT_CANCELED) },
                )
            }
        }
    }
}
