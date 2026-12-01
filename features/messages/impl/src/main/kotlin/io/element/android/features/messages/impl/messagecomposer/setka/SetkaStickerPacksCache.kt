package io.element.android.features.messages.impl.messagecomposer.setka

/** Process-wide snapshot of the user's sticker packs, so other screens (e.g. the attachment photo editor) can use them. */
object SetkaStickerPacksCache {
    @Volatile
    var packs: List<SetkaStickerPack> = emptyList()
}
