package com.tenli.oneview.ui.features.home

import com.tenli.oneview.data.local.UserSession
import com.tenli.oneview.model.network.EventData
import com.tenli.oneview.ui.utils.AiTypeHelper

fun findAllBoxes(event: EventData): List<List<Float>> {
    val d = event.data ?: return emptyList()
    val boxes = ArrayList<List<Float>>(8)

    fun addBox(b: List<Double>?) {
        if (b != null && b.size >= 4) {
            boxes.add(b.map { it.toFloat() })
        }
    }

    fun addFloatBox(b: List<Float>?) {
        if (b != null && b.size >= 4) {
            boxes.add(b)
        }
    }

    addBox(d.box)
    addBox(d.cropBox)
    addBox(d.cropBoxSnake)
    addBox(d.uniform?.cropBox)
    addBox(d.face?.cropBox)
    addBox(d.plate?.cropBox)
    addFloatBox(AiTypeHelper.extractQrCropBox(event))
    addFloatBox(AiTypeHelper.extractContainerCropBox(event))
    addBox(d.attribute?.cropBox)
    addBox(d.objectData?.cropBox)
    d.boxes?.forEach { item -> addBox(item.box) }

    return if (boxes.size <= 1) boxes else boxes.distinct()
}

fun getEventCropUrls(event: EventData): List<String> {
    val d = event.data ?: return emptyList()
    val containerId = d.containerId ?: d.containerIdSnake ?: "0"
    val domain = UserSession.domain.trimEnd('/')
    val serviceId = event.serviceId
    val urls = ArrayList<String>(4)

    fun addUrl(file: String?) {
        val clean = file?.trim()
        if (!clean.isNullOrEmpty() && clean != d.image) {
            val resolved = when {
                clean.startsWith("http://") || clean.startsWith("https://") -> clean
                clean.startsWith("/") -> "$domain$clean"
                else -> "$domain/Data/api/Data/Media/$serviceId/$containerId/$clean"
            }
            if (resolved !in urls) urls.add(resolved)
        }
    }

    (d.plate?.deblurCropImage ?: d.plate?.cropImage)?.let(::addUrl)
    AiTypeHelper.extractQrDeblurCropImage(event)?.let(::addUrl)
    AiTypeHelper.extractQrCropImage(event)?.let(::addUrl)
    AiTypeHelper.extractContainerCropImage(event)?.let(::addUrl)
    if (urls.isEmpty()) {
        addUrl(d.objectData?.cropImage)
        addUrl(d.uniform?.cropImage)
        val faceCrop = d.face?.cropImage ?: d.faceCrop ?: d.faceCropImageSnake ?: d.faceCropImage
        if (faceCrop != null) {
            addUrl(faceCrop)
        } else {
            val topCrop = d.cropImage ?: d.cropImageSnake
            if (topCrop != d.image) {
                addUrl(topCrop)
            }
        }
        addUrl(d.attribute?.cropImage)
    }
    return urls
}

fun getEventImageUrl(event: EventData): String? {
    val d = event.data ?: return null
    val filename = (
        d.image
            ?: d.fullImage
            ?: AiTypeHelper.extractContainerFullImage(event)
            ?: AiTypeHelper.extractQrFullImage(event)
            ?: d.cropImage
            ?: d.cropImageSnake
        )?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    if (filename.startsWith("http://") || filename.startsWith("https://")) return filename
    val domain = UserSession.domain.trimEnd('/')
    if (filename.startsWith("/")) return "$domain$filename"
    val containerId = d.containerId ?: d.containerIdSnake ?: "0"
    return "$domain/Data/api/Data/Media/${event.serviceId}/$containerId/$filename"
}

fun getEventVideoUrl(event: EventData): String? {
    val d = event.data ?: return null
    val filename = (d.video ?: d.videoUrl ?: d.focusVideo)?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    if (filename.startsWith("http://") || filename.startsWith("https://")) return filename
    val domain = UserSession.domain.trimEnd('/')
    if (filename.startsWith("/")) return "$domain$filename"
    val containerId = d.containerId ?: d.containerIdSnake ?: "0"
    return "$domain/Data/api/Data/Media/${event.serviceId}/$containerId/$filename"
}
