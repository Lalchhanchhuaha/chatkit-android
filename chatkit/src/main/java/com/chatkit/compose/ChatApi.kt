package com.chatkit.compose

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Feature switches and behavior for [ChatScreen]. */
@Immutable
public data class ChatConfig(
    public val showSenderNames: Boolean = false,
    public val dateLabel: String? = "Today",
    public val composerPlaceholder: String = "Message",
    public val showComposer: Boolean = true,
    public val enableVoiceRecorder: Boolean = true,
    public val enableVideoAttachments: Boolean = true,
    public val enableDocumentAttachments: Boolean = true,
    public val allowMultipleDocuments: Boolean = true,
    public val acceptedDocumentMimeTypes: List<String> = listOf("*/*"),
    public val automaticallyLoadIncomingImages: Boolean = true,
    /**
     * When true, explicitly downloaded incoming photos and videos are copied into
     * the device gallery (Pictures/Lungdi or Movies/Lungdi). Matches iOS ChatKit.
     */
    public val automaticallySavesDownloadedMediaToPhotos: Boolean = false,
    public val maximumMediaSelection: Int = 10,
    /**
     * Legacy TakePicture URI. Ignored: camera capture now uses an in-app CameraX
     * destination and writes cache files itself. Retained for binary compatibility.
     */
    @Deprecated("Camera capture no longer requires a host FileProvider URI")
    public val cameraCaptureUri: Uri? = null,
    /** When true and the device has a camera, show the composer camera button. */
    public val enableCameraCapture: Boolean = true,
    public val messageModificationWindowMillis: Long = 15 * 60 * 1000L,
    public val showDeliveryStatus: Boolean = false,
    public val enableSwipeToReply: Boolean = true,
    /** Number of rows from the oldest edge at which pagination is requested. */
    public val loadPreviousThreshold: Int = 1,
    /** Minimum initial history size before edge-triggered pagination starts. */
    public val olderMessagesPageSize: Int = 50,
)

/** Colors for every visible ChatKit surface. */
@Immutable
public data class ChatColors(
    public val background: Color,
    public val incomingBubble: Color,
    public val outgoingBubble: Color,
    public val accent: Color,
    public val accentContent: Color,
    public val composerBar: Color,
    public val composerField: Color,
    public val composerFieldBorder: Color,
    public val incomingText: Color,
    public val outgoingText: Color,
    public val incomingTimestamp: Color,
    public val outgoingTimestamp: Color,
    public val dateSeparatorBackground: Color,
    public val dateSeparatorText: Color,
    public val attachmentPanelBackground: Color,
    public val attachmentTileBackground: Color,
    public val thumbnailPlaceholder: Color,
    public val incomingBubbleBorder: Color,
    public val readReceipt: Color,
    public val typingIndicatorBubble: Color,
    public val typingIndicatorContent: Color,
    public val composerButtonBackground: Color = Color(0xFFEFF3F6),
    public val composerIcon: Color = Color(0xFF5F7186),
    /** Sender label when a reply quote references the current user's own message. */
    public val replyQuoteSelfSender: Color = accent,
    /** Left bar when a reply quote references the current user's own message (iOS gray). */
    public val replyQuoteSelfBar: Color = Color(0xFF9E9E9E),
)

/** Layout dimensions for message bubbles. */
@Immutable
public data class ChatDimensions(
    public val bubbleCornerRadius: Dp = 14.dp,
    /** Theme cap; [Dp.Unspecified] uses ~78% of container width (iOS ChatKit). */
    public val maximumBubbleWidth: Dp = Dp.Unspecified,
)

/** Defaults which follow Material light/dark colors through [ChatTheme]. */
public object ChatDefaults {
    /** Returns the default ChatKit palette. */
    @Composable
    public fun colors(): ChatColors = ChatTheme().toColors()
}

/**
 * Reusable, state-hoisted conversation UI. The host owns all durable messages and side effects.
 * Messages must be supplied oldest first and use stable IDs.
 */
@Composable
public fun ChatScreen(
    messages: List<ChatMessage>,
    modifier: Modifier = Modifier,
    config: ChatConfig = ChatConfig(),
    colors: ChatColors = ChatDefaults.colors(),
    dimensions: ChatDimensions = ChatDimensions(),
    attachmentResolver: AttachmentResolver = AttachmentResolver.None,
    isTyping: Boolean = false,
    typingIndicatorText: String = "Typing…",
    /** Peer is recording a voice message (iOS `isRecordingVoice`). Replaces the typing indicator. */
    isRecordingVoice: Boolean = false,
    recordingIndicatorText: String = "",
    onTyping: () -> Unit = {},
    /** Local mic presence: `true` when hold-to-record starts, `false` on release/cancel/send. */
    onVoiceRecordingPresenceChanged: (Boolean) -> Unit = {},
    onSubmit: ((ChatDraft) -> Unit)? = null,
    onSendText: (String) -> Unit = {},
    onMediaPicked: (List<ChatMediaAttachment>) -> Unit = {},
    onDocumentsPicked: (List<Uri>) -> Unit = {},
    onVoiceRecorded: (uri: Uri, durationMillis: Long) -> Unit = { _, _ -> },
    onOptimisticMessage: (ChatMessage) -> Unit = {},
    onCancelAttachmentUpload: (ChatAttachment) -> Unit = {},
    onCancelAttachmentDownload: (ChatAttachment) -> Unit = {},
    onRetryAttachmentDownload: (ChatAttachment) -> Unit = {},
    onRetryMessage: (messageId: String) -> Unit = {},
    onEditMessage: ((messageId: String, text: String) -> Unit)? = null,
    onDeleteMessage: ((messageId: String) -> Unit)? = null,
    onLoadPreviousMessages: (() -> Unit)? = null,
    /** iOS ChatKit `hasMoreOlderMessages` — gates edge-triggered older-history loads. */
    hasMoreOlderMessages: Boolean = true,
    /** iOS ChatKit `isLoadingOlderMessages` — spinner + suppresses duplicate requests. */
    isLoadingOlderMessages: Boolean = false,
    onReplyToMessage: (ChatMessage) -> Unit = {},
    onCallLogTap: ((ChatMessage) -> Unit)? = null,
    deliveryStatusContent: (@Composable (status: DeliveryStatus, onRetry: () -> Unit) -> Unit)? = null,
    /** Stable channel/conversation ID. Changing it resets transient UI and scrolls to the newest message. */
    conversationId: String? = null,
) {
    val theme = colors.toTheme(dimensions, config.showDeliveryStatus)
    @Suppress("DEPRECATION")
    val legacyCameraUri = config.cameraCaptureUri
    ChatView(
        messages = messages,
        modifier = modifier,
        showsSender = config.showSenderNames,
        dateLabel = config.dateLabel,
        composerPlaceholder = config.composerPlaceholder,
        theme = theme,
        isTyping = isTyping,
        typingIndicatorText = typingIndicatorText,
        isRecordingVoice = isRecordingVoice,
        recordingIndicatorText = recordingIndicatorText,
        onTyping = onTyping,
        onVoiceRecordingPresenceChanged = onVoiceRecordingPresenceChanged,
        showsComposer = config.showComposer,
        showsVoiceRecorder = config.enableVoiceRecorder,
        showsVideoAttachments = config.enableVideoAttachments,
        showsDocumentAttachments = config.enableDocumentAttachments,
        allowsMultipleDocumentSelection = config.allowMultipleDocuments,
        documentMimeTypes = config.acceptedDocumentMimeTypes,
        automaticallyLoadsImages = config.automaticallyLoadIncomingImages,
        automaticallySavesDownloadedMediaToPhotos = config.automaticallySavesDownloadedMediaToPhotos,
        maximumMediaSelection = config.maximumMediaSelection.coerceAtLeast(1),
        cameraCaptureUri = legacyCameraUri,
        enableCameraCapture = config.enableCameraCapture,
        attachmentResolver = attachmentResolver,
        onMediaPicked = onMediaPicked,
        onDocumentsPicked = onDocumentsPicked,
        onVoiceRecorded = onVoiceRecorded,
        onOptimisticMessage = onOptimisticMessage,
        onCancelAttachmentUpload = onCancelAttachmentUpload,
        onCancelAttachmentDownload = onCancelAttachmentDownload,
        onRetryAttachmentDownload = onRetryAttachmentDownload,
        onMessageRetry = onRetryMessage,
        modificationWindowMillis = config.messageModificationWindowMillis,
        onEditMessage = onEditMessage,
        onDeleteMessage = onDeleteMessage,
        onLoadPreviousMessages = onLoadPreviousMessages,
        hasMoreOlderMessages = hasMoreOlderMessages,
        isLoadingOlderMessages = isLoadingOlderMessages,
        olderMessagesPageSize = config.olderMessagesPageSize.coerceAtLeast(1),
        loadPreviousThreshold = config.loadPreviousThreshold.coerceAtLeast(1),
        swipeToReplyEnabled = config.enableSwipeToReply,
        onReplyToMessage = onReplyToMessage,
        onCallLogTap = onCallLogTap,
        onSubmit = onSubmit,
        onSend = onSendText,
        deliveryStatusContent = deliveryStatusContent,
        conversationId = conversationId,
    )
}

private fun ChatTheme.toColors(): ChatColors = ChatColors(
    backgroundColor, incomingBubbleColor, outgoingBubbleColor, accentColor, accentContentColor,
    composerBarColor, composerFieldBackground, composerFieldBorderColor, incomingTextColor,
    outgoingTextColor, incomingTimestampColor, outgoingTimestampColor, dateSeparatorBackground,
    dateSeparatorTextColor, attachmentPanelBackgroundColor, attachmentTileBackgroundColor,
    thumbnailPlaceholderBackgroundColor, incomingBubbleBorderColor, readReceiptColor,
    typingIndicatorBubbleColor, typingIndicatorTextColor, composerButtonBackgroundColor,
    composerIconColor, replyQuoteSelfSenderColor, replyQuoteSelfBarColor,
)

private fun ChatColors.toTheme(dimensions: ChatDimensions, showDeliveryStatus: Boolean): ChatTheme =
    ChatTheme(
        backgroundColor = background,
        incomingBubbleColor = incomingBubble,
        outgoingBubbleColor = outgoingBubble,
        accentColor = accent,
        accentContentColor = accentContent,
        composerBarColor = composerBar,
        composerFieldBackground = composerField,
        composerFieldBorderColor = composerFieldBorder,
        incomingTextColor = incomingText,
        outgoingTextColor = outgoingText,
        incomingTimestampColor = incomingTimestamp,
        outgoingTimestampColor = outgoingTimestamp,
        dateSeparatorBackground = dateSeparatorBackground,
        dateSeparatorTextColor = dateSeparatorText,
        attachmentPanelBackgroundColor = attachmentPanelBackground,
        attachmentTileBackgroundColor = attachmentTileBackground,
        thumbnailPlaceholderBackgroundColor = thumbnailPlaceholder,
        incomingBubbleBorderColor = incomingBubbleBorder,
        readReceiptColor = readReceipt,
        typingIndicatorBubbleColor = typingIndicatorBubble,
        typingIndicatorTextColor = typingIndicatorContent,
        composerButtonBackgroundColor = composerButtonBackground,
        composerIconColor = composerIcon,
        replyQuoteSelfSenderColor = replyQuoteSelfSender,
        replyQuoteSelfBarColor = replyQuoteSelfBar,
        bubbleCornerRadius = dimensions.bubbleCornerRadius,
        messageMaximumWidth = dimensions.maximumBubbleWidth,
        showsDeliveryStatus = showDeliveryStatus,
    )
