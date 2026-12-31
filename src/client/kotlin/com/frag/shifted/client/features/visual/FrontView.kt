package com.frag.shifted.client.features.visual

import com.frag.shifted.client.config.ConfManager
import net.minecraft.client.CameraType

// skips the front view on f5
object FrontView {
    fun next(view: CameraType) =
        if (view == CameraType.THIRD_PERSON_FRONT && ConfManager.config.visual.skipFront) CameraType.FIRST_PERSON else view
}