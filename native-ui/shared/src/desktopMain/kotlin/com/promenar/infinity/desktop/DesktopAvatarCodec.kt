package com.promenar.infinity.ui.settings

import com.promenar.infinity.data.wallpaper.readDesktopImage
import java.io.File

internal actual fun platformAvatarDecodes(file: File): Boolean =
    readDesktopImage(file, AvatarStore.MAX_AVATAR_PIXELS, AvatarStore.MAX_AVATAR_DIMENSION) != null
