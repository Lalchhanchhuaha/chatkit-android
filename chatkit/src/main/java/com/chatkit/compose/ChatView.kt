package com.chatkit.compose

import android.Manifest
import android.media.MediaMetadataRetriever
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Reply
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.core.content.ContextCompat
import kotlinx.coroutines.withContext
import java.time.Instant
import java.util.UUID

/**
 * A state-hoisted conversation surface. The host remains the source of truth for [messages].
 * ChatKit owns only temporary composer, picker, recorder, and optimistic-row state.
 *
 * @param dateLabel Kept for API compatibility with iOS ChatKit; day pills are derived from
 * message timestamps automatically.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
public fun ChatView(
    messages: List<ChatMessage>,
    modifier: Modifier = Modifier,
    showsSender: Boolean = false,
    @Suppress("UNUSED_PARAMETER") dateLabel: String? = "Today",
    composerPlaceholder: String = "Message",
    theme: ChatTheme = ChatTheme(),
    isTyping: Boolean = false,
    typingIndicatorText: String = "Typing…",
    isRecordingVoice: Boolean = false,
    recordingIndicatorText: String = "",
    showsVoiceRecorder: Boolean = true,
    showsVideoAttachments: Boolean = true,
    allowsMultipleDocumentSelection: Boolean = true,
    documentMimeTypes: List<String> = listOf("*/*"),
    automaticallyLoadsImages: Boolean = true,
    automaticallySavesDownloadedMediaToPhotos: Boolean = false,
    maximumMediaSelection: Int = 10,
    @Suppress("UNUSED_PARAMETER") cameraCaptureUri: Uri? = null,
    enableCameraCapture: Boolean = true,
    showsComposer: Boolean = true,
    showsDocumentAttachments: Boolean = true,
    attachmentResolver: AttachmentResolver = AttachmentResolver.None,
    onDocumentSelection: ((List<Uri>) -> Unit)? = null,
    onAttachmentTap: () -> Unit = {},
    onMediaPicked: (List<ChatMediaAttachment>) -> Unit = {},
    onDocumentsPicked: (List<Uri>) -> Unit = {},
    onVoiceRecordTap: () -> Unit = {},
    onVoiceRecorded: (uri: Uri, durationMillis: Long) -> Unit = { _, _ -> },
    onVoiceRecordingCancelled: () -> Unit = {},
    onVoiceRecordingPresenceChanged: (Boolean) -> Unit = {},
    onOptimisticMessage: (ChatMessage) -> Unit = {},
    onCancelAttachmentUpload: (ChatAttachment) -> Unit = {},
    onCancelAttachmentDownload: (ChatAttachment) -> Unit = {},
    onRetryAttachmentDownload: (ChatAttachment) -> Unit = {},
    onMessageRetry: (String) -> Unit = {},
    modificationWindowMillis: Long = 15 * 60 * 1000L,
    onEditMessage: ((String, String) -> Unit)? = null,
    onDeleteMessage: ((String) -> Unit)? = null,
    onLoadPreviousMessages: (() -> Unit)? = null,
    hasMoreOlderMessages: Boolean = true,
    isLoadingOlderMessages: Boolean = false,
    loadPreviousThreshold: Int = 1,
    olderMessagesPageSize: Int = 50,
    swipeToReplyEnabled: Boolean = true,
    onReplyToMessage: (ChatMessage) -> Unit = {},
    onCallLogTap: ((ChatMessage) -> Unit)? = null,
    onTyping: () -> Unit = {},
    onSubmit: ((ChatDraft) -> Unit)? = null,
    onSend: (String) -> Unit = {},
    attachmentContent: (@Composable (ChatAttachment) -> Unit)? = null,
    deliveryStatusContent: (@Composable (status: DeliveryStatus, onRetry: () -> Unit) -> Unit)? = null,
    /** Stable channel/conversation ID. Supply this when one ChatView instance can show multiple chats. */
    conversationId: String? = null,
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    // Give each conversation an independent scroll position. With no ID, retain the
    // legacy single-conversation behavior and let MessageList use its ID-overlap fallback.
    val listState = key(conversationId) { rememberLazyListState() }
    val composerFocusRequester = remember { FocusRequester() }
    val recorder = remember(context) { VoiceRecorder(context.applicationContext) }
    val audioPlayer = remember(context) { AudioPlayerController(context.applicationContext) }

    var draft by remember(conversationId) { mutableStateOf("") }
    var dismissedComposerLinkUrl by remember(conversationId) { mutableStateOf<String?>(null) }
    var replyingTo by remember(conversationId) { mutableStateOf<ChatMessage?>(null) }
    var isAttachmentPickerPresented by remember(conversationId) { mutableStateOf(false) }
    var isCameraPresented by remember(conversationId) { mutableStateOf(false) }
    var cameraSessionKey by remember(conversationId) { mutableIntStateOf(0) }
    var galleryReviewItems by remember(conversationId) {
        mutableStateOf<List<ChatMediaAttachment>>(emptyList())
    }
    var editingMessage by remember(conversationId) { mutableStateOf<ChatMessage?>(null) }
    var selectedMessageIds by remember(conversationId) { mutableStateOf<Set<String>>(emptySet()) }
    val isMessageSelectionMode = selectedMessageIds.isNotEmpty()
    val isEditingMessage = editingMessage != null
    val pendingMedia = remember(conversationId) { mutableStateListOf<ChatMediaAttachment>() }
    val pendingDocuments = remember(conversationId) { mutableStateListOf<Uri>() }
    val optimisticMessages = remember(conversationId) { mutableStateListOf<ChatMessage>() }

    var isRecording by remember(conversationId) { mutableStateOf(false) }
    var isVoiceRecordingLocked by remember(conversationId) { mutableStateOf(false) }
    var isVoiceGestureActive by remember(conversationId) { mutableStateOf(false) }
    var isVoiceLockArmed by remember(conversationId) { mutableStateOf(false) }
    var isVoiceCancelArmed by remember(conversationId) { mutableStateOf(false) }
    var voiceDragOffset by remember(conversationId) { mutableFloatStateOf(0f) }
    var voiceVerticalDragOffset by remember(conversationId) { mutableFloatStateOf(0f) }
    var voiceRecorderAlert by remember(conversationId) { mutableStateOf<Pair<String, String>?>(null) }

    var isViewingNewest by remember(conversationId) { mutableStateOf(true) }
    var unreadIncomingCount by remember(conversationId) { mutableIntStateOf(0) }
    var scrollToNewestRequest by remember(conversationId) { mutableIntStateOf(0) }

    // A recorder is a process resource rather than Compose state. Stop an active
    // recording when navigation changes the conversation under this surface.
    LaunchedEffect(conversationId) { recorder.cancel() }

    // Snapshot host messages so in-place SnapshotStateList mutations invalidate remember.
    val hostMessages = messages.toList()
    val pendingOptimistic = optimisticMessages.toList()
    val displayedMessages = remember(hostMessages, pendingOptimistic) {
        reconcileMessages(hostMessages, pendingOptimistic)
    }
    val hostMessageIds = remember(hostMessages) {
        hostMessages.asSequence().map(ChatMessage::id).toHashSet()
    }

    LaunchedEffect(hostMessageIds) {
        optimisticMessages.removeAll { it.id in hostMessageIds }
        val availableIds = displayedMessages.asSequence().map(ChatMessage::id).toSet()
        selectedMessageIds = selectedMessageIds.intersect(availableIds)
        if (editingMessage != null && editingMessage?.id !in availableIds) {
            editingMessage = null
            draft = ""
        }
        if (replyingTo != null && displayedMessages.none { it.id == replyingTo?.id }) {
            replyingTo = null
        }
    }

    LaunchedEffect(replyingTo?.id, showsComposer) {
        if (replyingTo != null && showsComposer) {
            composerFocusRequester.requestFocus()
            keyboardController?.show()
        }
    }

    val mimeArray = remember(documentMimeTypes) { documentMimeTypes.toTypedArray() }
    val deviceHasCamera = remember(context) { ChatCameraFiles.deviceHasCamera(context) }
    val showsCameraButton = enableCameraCapture && deviceHasCamera
    val scope = rememberCoroutineScope()
    val photoPickerMediaType = remember(showsVideoAttachments) {
        if (showsVideoAttachments) {
            ActivityResultContracts.PickVisualMedia.ImageAndVideo
        } else {
            ActivityResultContracts.PickVisualMedia.ImageOnly
        }
    }
    val photoPickerMaxItems = maximumMediaSelection.coerceAtLeast(1)

    fun openGalleryReview(uris: List<Uri>) {
        pendingMedia.clear()
        pendingDocuments.clear()
        val items = uris.map { mediaAttachmentFromPickerUri(context, it, enrich = false) }
        galleryReviewItems = items
        scope.launch {
            val enriched = withContext(Dispatchers.IO) {
                items.map { mediaAttachmentFromPickerUri(context, it.localUri, enrich = true) }
            }
            if (galleryReviewItems.map { it.id } == items.map { it.id }) {
                galleryReviewItems = enriched
            }
        }
    }

    fun submitGalleryReview(caption: String, media: List<ChatMediaAttachment>) {
        val text = caption.trim()
        val optimistic = ChatMessage(
            id = UUID.randomUUID().toString(),
            text = if (onSubmit == null) "" else text,
            timestamp = Instant.now(),
            direction = MessageDirection.Outgoing,
            deliveryStatus = DeliveryStatus.None,
            replyToMessageId = replyingTo?.id,
            replyToMessageText = replyingTo?.replyPreviewText(),
            replyToSenderName = replyingTo?.let { if (it.isIncoming) it.senderName else "You" },
            replyToWasIncoming = replyingTo?.isIncoming,
            replyToAttachment = replyingTo?.replyPreviewAttachment(),
            attachments = media.map(ChatCameraFiles::makeOptimisticAttachment),
        )
        optimisticMessages += optimistic
        onOptimisticMessage(optimistic)
        val draft = ChatDraft(
            text = text,
            media = media,
            replyToMessageId = replyingTo?.id,
        )
        if (onSubmit != null) {
            onSubmit(draft)
        } else {
            onMediaPicked(media)
            if (text.isNotEmpty()) onSend(text)
        }
        replyingTo = null
        galleryReviewItems = emptyList()
    }

    val singlePhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        isAttachmentPickerPresented = false
        if (uri == null) return@rememberLauncherForActivityResult
        openGalleryReview(listOf(uri))
    }
    val multiPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(
            maxItems = photoPickerMaxItems.coerceIn(2, 100),
        ),
    ) { uris ->
        isAttachmentPickerPresented = false
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        openGalleryReview(uris)
    }
    val multiDocumentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        uris.forEach { uri ->
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
        }
        handleDocumentPick(uris, pendingMedia, pendingDocuments, onDocumentSelection)
    }
    val singleDocumentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        uri?.let {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    it,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
        }
        handleDocumentPick(
            listOfNotNull(uri),
            pendingMedia,
            pendingDocuments,
            onDocumentSelection,
        )
    }

    fun launchDocumentPicker() {
        isAttachmentPickerPresented = false
        if (allowsMultipleDocumentSelection) {
            multiDocumentPicker.launch(mimeArray)
        } else {
            singleDocumentPicker.launch(mimeArray)
        }
    }

    fun launchPhotoPicker() {
        // Android Photo Picker — no READ_MEDIA_* permission (Play policy).
        val request = PickVisualMediaRequest(photoPickerMediaType)
        if (photoPickerMaxItems <= 1) {
            singlePhotoPicker.launch(request)
        } else {
            multiPhotoPicker.launch(request)
        }
    }

    fun presentAttachmentPicker() {
        onAttachmentTap()
        keyboardController?.hide()
        focusManager.clearFocus(force = true)
        pendingMedia.clear()
        pendingDocuments.clear()
        if (showsDocumentAttachments) {
            // Chooser sheet: Photos & videos (system picker) or Document.
            isAttachmentPickerPresented = true
        } else {
            // No document option — open the system photo picker directly.
            launchPhotoPicker()
        }
    }

    fun dismissAttachmentPicker() {
        if (!isAttachmentPickerPresented && pendingMedia.isEmpty() && pendingDocuments.isEmpty()) return
        pendingMedia.clear()
        pendingDocuments.clear()
        isAttachmentPickerPresented = false
    }

    fun dismissInputPanels() {
        keyboardController?.hide()
        focusManager.clearFocus(force = true)
        dismissAttachmentPicker()
    }

    fun canSelectMessage(message: ChatMessage): Boolean {
        // iOS: delete-for-everyone tombstones stay selectable so the bubble can be
        // removed locally. Edit stays disabled for those rows in the toolbar.
        if (onDeleteMessage != null) return true
        if (message.isDeletedPlaceholder()) return false
        return onEditMessage != null &&
            message.attachments.isEmpty() &&
            message.canEdit(Instant.now(), modificationWindowMillis)
    }

    fun beginMessageSelection(message: ChatMessage) {
        if (!canSelectMessage(message)) return
        dismissInputPanels()
        replyingTo = null
        editingMessage = null
        selectedMessageIds = selectedMessageIds + message.id
    }

    fun toggleMessageSelection(message: ChatMessage) {
        // This callback can be retained by a stable LazyColumn row from before
        // the first long press. Do not gate it on the captured selection-mode
        // Boolean; the full-row selection surface is only composed while active.
        if (!canSelectMessage(message)) return
        selectedMessageIds = if (message.id in selectedMessageIds) {
            selectedMessageIds - message.id
        } else {
            selectedMessageIds + message.id
        }
    }

    fun beginEditingSelected() {
        val selected = displayedMessages.singleOrNull { it.id in selectedMessageIds } ?: return
        if (onEditMessage == null || selected.attachments.isNotEmpty() ||
            !selected.canEdit(Instant.now(), modificationWindowMillis)
        ) return
        selectedMessageIds = emptySet()
        replyingTo = null
        editingMessage = selected
        draft = selected.text.trim()
        composerFocusRequester.requestFocus()
        keyboardController?.show()
    }

    fun deleteSelectedMessages() {
        if (onDeleteMessage == null) return
        val ids = selectedMessageIds
        selectedMessageIds = emptySet()
        ids.forEach(onDeleteMessage)
    }

    fun openCameraCapture() {
        dismissInputPanels()
        cameraSessionKey += 1
        isCameraPresented = true
    }

    fun submitCameraCapture(capture: CapturedMedia) {
        val media = ChatCameraFiles.toMediaAttachment(capture)
        val caption = capture.caption.trim()
        val optimistic = ChatMessage(
            id = UUID.randomUUID().toString(),
            text = caption,
            timestamp = Instant.now(),
            direction = MessageDirection.Outgoing,
            deliveryStatus = DeliveryStatus.None,
            replyToMessageId = replyingTo?.id,
            replyToMessageText = replyingTo?.replyPreviewText(),
            replyToSenderName = replyingTo?.let { if (it.isIncoming) it.senderName else "You" },
            replyToWasIncoming = replyingTo?.isIncoming,
            replyToAttachment = replyingTo?.replyPreviewAttachment(),
            attachments = listOf(ChatCameraFiles.makeOptimisticAttachment(media)),
        )
        optimisticMessages += optimistic
        onOptimisticMessage(optimistic)
        val draft = ChatDraft(
            text = caption,
            media = listOf(media),
            replyToMessageId = replyingTo?.id,
        )
        if (onSubmit != null) {
            onSubmit(draft)
        } else {
            onMediaPicked(listOf(media))
            if (caption.isNotEmpty()) onSend(caption)
        }
        replyingTo = null
    }

    fun startRecording(): Boolean {
        val started = recorder.start()
        isRecording = started
        if (!started) {
            voiceRecorderAlert = "Recording Could Not Start" to
                "Check microphone access and the selected audio input, then try again."
        }
        return started
    }

    val audioPermission = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted && startRecording()) {
            isVoiceRecordingLocked = true
            isVoiceGestureActive = false
        } else {
            isVoiceRecordingLocked = false
            isVoiceGestureActive = false
            isVoiceLockArmed = false
            isVoiceCancelArmed = false
            if (!granted) {
                voiceRecorderAlert = "Microphone Access Required" to
                    "Allow microphone access in Settings to record voice messages."
            }
        }
    }

    fun ensureRecordingPermissionAndStart(): Boolean {
        onVoiceRecordTap()
        dismissAttachmentPicker()
        return if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            startRecording()
        } else {
            audioPermission.launch(Manifest.permission.RECORD_AUDIO)
            false
        }
    }

    fun deliverVoiceRecording(recording: VoiceRecorder.Recording) {
        val id = UUID.randomUUID().toString()
        val optimistic = ChatMessage(
            id = id,
            text = "",
            timestamp = Instant.now(),
            direction = MessageDirection.Outgoing,
            deliveryStatus = DeliveryStatus.None,
            replyToMessageId = replyingTo?.id,
            replyToMessageText = replyingTo?.replyPreviewText(),
            replyToSenderName = replyingTo?.let { if (it.isIncoming) it.senderName else "You" },
            replyToWasIncoming = replyingTo?.isIncoming,
            replyToAttachment = replyingTo?.replyPreviewAttachment(),
            attachments = listOf(
                ChatAttachment(
                    id = id,
                    fileName = "voice-note.m4a",
                    mimeType = "audio/mp4",
                    durationMillis = recording.durationMillis,
                    localUri = recording.uri,
                    transferState = TransferState.Uploading(0f),
                ),
            ),
        )
        optimisticMessages += optimistic
        onOptimisticMessage(optimistic)
        onVoiceRecorded(recording.uri, recording.durationMillis)
        replyingTo = null
    }

    fun finishVoiceRecording() {
        recorder.finish()?.let(::deliverVoiceRecording) ?: recorder.cancel()
        isRecording = false
        isVoiceRecordingLocked = false
        isVoiceGestureActive = false
        isVoiceLockArmed = false
        isVoiceCancelArmed = false
        voiceDragOffset = 0f
        voiceVerticalDragOffset = 0f
    }

    fun cancelVoiceRecording() {
        recorder.cancel()
        isRecording = false
        isVoiceRecordingLocked = false
        isVoiceGestureActive = false
        isVoiceLockArmed = false
        isVoiceCancelArmed = false
        voiceDragOffset = 0f
        voiceVerticalDragOffset = 0f
        onVoiceRecordingCancelled()
    }

    fun submit() {
        val text = draft.trim()
        editingMessage?.let { editing ->
            if (text.isNotEmpty()) onEditMessage?.invoke(editing.id, text)
            editingMessage = null
            draft = ""
            return
        }
        if (text.isEmpty() && pendingMedia.isEmpty() && pendingDocuments.isEmpty()) return

        if (pendingMedia.isNotEmpty() || pendingDocuments.isNotEmpty()) {
            val optimistic = ChatMessage(
                id = UUID.randomUUID().toString(),
                text = if (onSubmit == null) "" else text,
                timestamp = Instant.now(),
                direction = MessageDirection.Outgoing,
                deliveryStatus = DeliveryStatus.None,
                replyToMessageId = replyingTo?.id,
                replyToMessageText = replyingTo?.replyPreviewText(),
                replyToSenderName = replyingTo?.let { if (it.isIncoming) it.senderName else "You" },
                replyToWasIncoming = replyingTo?.isIncoming,
                replyToAttachment = replyingTo?.replyPreviewAttachment(),
                attachments = pendingMedia.map { media ->
                    ChatCameraFiles.makeOptimisticAttachment(media)
                } + pendingDocuments.mapIndexed { index, uri ->
                    ChatAttachment(
                        id = "${uri}#$index",
                        fileName = uri.lastPathSegment ?: "document-${index + 1}",
                        mimeType = context.contentResolver.getType(uri),
                        localUri = uri,
                        transferState = TransferState.Uploading(0f),
                    )
                },
            )
            optimisticMessages += optimistic
            onOptimisticMessage(optimistic)
        }

        val submission = buildDraft(
            text,
            pendingMedia.toList(),
            pendingDocuments.toList(),
            replyingTo?.id,
        )
        if (onSubmit != null) {
            onSubmit(submission)
        } else {
            if (submission.media.isNotEmpty()) onMediaPicked(submission.media)
            if (submission.documents.isNotEmpty()) onDocumentsPicked(submission.documents)
            if (submission.text.isNotEmpty()) onSend(submission.text)
        }
        draft = ""
        replyingTo = null
        dismissAttachmentPicker()
    }

    val canSend = draft.isNotBlank() || pendingMedia.isNotEmpty() || pendingDocuments.isNotEmpty()
    val isVoiceRecorderActive = isRecording || isVoiceGestureActive
    // iOS emits recording presence as soon as the mic is held and clears it on
    // release/cancel/send/leave. One effect keeps every path (gesture, lock, cancel) in sync.
    val currentOnVoiceRecordingPresenceChanged by rememberUpdatedState(onVoiceRecordingPresenceChanged)
    LaunchedEffect(isVoiceRecorderActive) {
        if (isVoiceRecorderActive) currentOnVoiceRecordingPresenceChanged(true)
        else currentOnVoiceRecordingPresenceChanged(false)
    }
    DisposableEffect(Unit) {
        onDispose { currentOnVoiceRecordingPresenceChanged(false) }
    }
    val voiceDuration = rememberVoiceDurationMillis(isRecording, recorder)
    val voiceLevel = rememberVoiceLevel(isRecording, recorder)
    val density = LocalDensity.current
    val lockPadLiftPx = voiceLockPadLiftPx(voiceVerticalDragOffset, density)
    val lockPadBottom = voiceLockPadBottomPadding(lockPadLiftPx, density)

    DisposableEffect(recorder) {
        onDispose {
            recorder.cancel()
            audioPlayer.release()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(theme.backgroundColor),
    ) {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                MessageList(
                    messages = displayedMessages,
                    conversationId = conversationId,
                    listState = listState,
                    showsSender = showsSender,
                    theme = theme,
                    isRecordingVoice = isRecordingVoice,
                    recordingIndicatorText = recordingIndicatorText,
                    isViewingNewest = isViewingNewest,
                    unreadIncomingCount = unreadIncomingCount,
                    onTranscriptTap = ::dismissInputPanels,
                    onMessageRetry = onMessageRetry,
                    onReplyMessage = if (swipeToReplyEnabled && showsComposer) {
                        { message ->
                            // Tombstones and call logs stay selectable for local delete, not reply targets.
                            if (!message.isDeletedPlaceholder() && message.callLog == null) {
                                replyingTo = message
                                onReplyToMessage(message)
                            }
                        }
                    } else {
                        null
                    },
                    onCallLogTap = onCallLogTap,
                    isMessageSelectionMode = isMessageSelectionMode,
                    selectedMessageIds = selectedMessageIds,
                    onMessageLongPress = if (
                        (swipeToReplyEnabled && showsComposer) ||
                            onEditMessage != null || onDeleteMessage != null
                    ) {
                        ::beginMessageSelection
                    } else {
                        null
                    },
                    onMessageSelectionTap = ::toggleMessageSelection,
                    onLoadPreviousMessages = onLoadPreviousMessages,
                    hasMoreOlderMessages = hasMoreOlderMessages,
                    isLoadingOlderMessages = isLoadingOlderMessages,
                    olderMessagesPageSize = olderMessagesPageSize,
                    loadPreviousThreshold = loadPreviousThreshold,
                    onUnreadIncomingCountChanged = { unreadIncomingCount = it },
                    onNewestVisibilityChanged = { isNewestVisible ->
                        isViewingNewest = isNewestVisible
                        if (isNewestVisible) unreadIncomingCount = 0
                    },
                    scrollToNewestRequest = scrollToNewestRequest,
                    onJumpToNewest = { scrollToNewestRequest += 1 },
                    attachmentContent = attachmentContent,
                    automaticallyLoadsImages = automaticallyLoadsImages,
                    automaticallySavesDownloadedMediaToPhotos = automaticallySavesDownloadedMediaToPhotos,
                    attachmentResolver = attachmentResolver,
                    onCancelAttachmentUpload = onCancelAttachmentUpload,
                    onCancelAttachmentDownload = onCancelAttachmentDownload,
                    onRetryAttachmentDownload = onRetryAttachmentDownload,
                    audioPlayer = audioPlayer,
                    deliveryStatusContent = deliveryStatusContent,
                    isTyping = isTyping && isViewingNewest &&
                        !isEditingMessage && !isMessageSelectionMode,
                    typingIndicatorText = typingIndicatorText,
                    modifier = Modifier.fillMaxSize(),
                )
                // iOS ChatView: ProgressView overlay while older history loads.
                if (isLoadingOlderMessages) {
                    CircularProgressIndicator(
                        color = theme.accentColor,
                        strokeWidth = 2.dp,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 10.dp)
                            .size(28.dp),
                    )
                }
            }

        // Smart VC detail layout: only the natural-height footer receives bottom insets.
        // The weighted transcript yields space as the keyboard or attachment panel grows.
        // iOS: panel sits above the composer; tapping the field keeps the panel open and
        // both ride up together with the keyboard via shared ime insets.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars)),
        ) {
        // iOS: `.transition(.move(edge: .bottom))` — solid slide, no fade (fade
        // flashed the transcript for a frame while the keyboard/layout moved).
        AnimatedVisibility(
            visible = isAttachmentPickerPresented,
            enter = slideInVertically(
                animationSpec = tween(durationMillis = 280, easing = EaseInOut),
                initialOffsetY = { fullHeight -> fullHeight },
            ),
            exit = slideOutVertically(
                animationSpec = tween(durationMillis = 240, easing = EaseInOut),
                targetOffsetY = { fullHeight -> fullHeight },
            ),
        ) {
            AttachmentPanel(
                theme = theme,
                showsVideoAttachments = showsVideoAttachments,
                showsDocumentAttachments = showsDocumentAttachments,
                onClose = ::dismissAttachmentPicker,
                onPhotoLibraryRequested = {
                    isAttachmentPickerPresented = false
                    launchPhotoPicker()
                },
                onDocumentPickerRequested = ::launchDocumentPicker,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (isMessageSelectionMode || showsComposer) Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(theme.composerBarColor)
                .animateContentSize(
                    animationSpec = tween(180, easing = FastOutSlowInEasing),
                    alignment = Alignment.BottomCenter,
                ),
        ) {
            HorizontalDivider(
                thickness = 0.5.dp,
                color = if (isMessageSelectionMode) {
                    theme.composerFieldBorderColor.copy(alpha = 0.45f)
                } else {
                    Color.Black.copy(alpha = 0.08f)
                },
            )
            if (isMessageSelectionMode) {
                val selectedMessages = displayedMessages.filter { it.id in selectedMessageIds }
                MessageSelectionToolbar(
                    count = selectedMessageIds.size,
                    canEdit = selectedMessages.size == 1 &&
                        selectedMessages.firstOrNull()?.let {
                            onEditMessage != null &&
                                !it.isDeletedPlaceholder() &&
                                it.attachments.isEmpty() &&
                                it.canEdit(Instant.now(), modificationWindowMillis)
                        } == true,
                    canDelete = onDeleteMessage != null,
                    theme = theme,
                    onCancel = { selectedMessageIds = emptySet() },
                    onEdit = ::beginEditingSelected,
                    onDelete = ::deleteSelectedMessages,
                )
            } else {
            val detectedComposerLinkUrl = remember(draft, isEditingMessage) {
                if (isEditingMessage) null else ChatLinkSupport.firstUrl(draft)
            }
            LaunchedEffect(detectedComposerLinkUrl) {
                if (dismissedComposerLinkUrl != null && detectedComposerLinkUrl != dismissedComposerLinkUrl) {
                    dismissedComposerLinkUrl = null
                }
            }
            val composerLinkUrl = if (
                detectedComposerLinkUrl != null &&
                detectedComposerLinkUrl != dismissedComposerLinkUrl &&
                !isVoiceRecorderActive
            ) {
                detectedComposerLinkUrl
            } else {
                null
            }
            if (composerLinkUrl != null) {
                ChatLinkPreviewCard(
                    url = composerLinkUrl,
                    isIncoming = true,
                    showsDismiss = true,
                    onDismiss = { dismissedComposerLinkUrl = composerLinkUrl },
                    messageTextColor = theme.incomingTextColor,
                    secondaryTextColor = theme.incomingTimestampColor,
                    modifier = Modifier
                        .padding(horizontal = 12.dp)
                        .padding(top = 8.dp),
                )
            }
            editingMessage?.let { message ->
                EditingComposerPreview(
                    message = message,
                    theme = theme,
                    onCancel = {
                        editingMessage = null
                        draft = ""
                    },
                )
            }
            replyingTo?.let { message ->
                ReplyComposerPreview(
                    message = message,
                    theme = theme,
                    attachmentResolver = attachmentResolver,
                    onCancel = { replyingTo = null },
                )
            }
            if ((pendingMedia.isNotEmpty() || pendingDocuments.isNotEmpty()) && !isAttachmentPickerPresented) {
                PendingAttachments(
                    media = pendingMedia,
                    documents = pendingDocuments,
                    theme = theme,
                    onRemoveMedia = { removed ->
                        pendingMedia.remove(removed)
                    },
                    onClearDocuments = {
                        pendingDocuments.clear()
                    },
                )
            }
            Box {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    // Single weighted leading slot keeps the trailing mic identity stable.
                    Box(modifier = Modifier.weight(1f)) {
                        when {
                            isVoiceRecordingLocked -> {
                                LockedVoiceRecordingStatus(
                                    theme = theme,
                                    durationMillis = voiceDuration,
                                    level = voiceLevel,
                                    onDiscard = ::cancelVoiceRecording,
                                    onSend = ::finishVoiceRecording,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            isVoiceRecorderActive -> {
                                UnlockedVoiceRecordingStatus(
                                    theme = theme,
                                    durationMillis = voiceDuration,
                                    level = voiceLevel,
                                    isCancelArmed = isVoiceCancelArmed,
                                    dragOffsetX = voiceDragOffset,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            else -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.Bottom,
                                ) {
                                    ComposerButton(
                                        icon = if (isAttachmentPickerPresented) {
                                            Icons.Default.Close
                                        } else {
                                            Icons.Default.Add
                                        },
                                        contentDescription = if (isAttachmentPickerPresented) {
                                            "Close attachment picker"
                                        } else {
                                            "Add attachment"
                                        },
                                        enabled = !isEditingMessage,
                                        theme = theme,
                                    ) {
                                        if (isAttachmentPickerPresented) {
                                            dismissAttachmentPicker()
                                        } else {
                                            presentAttachmentPicker()
                                        }
                                    }
                                    if (showsCameraButton) {
                                        Spacer(Modifier.width(8.dp))
                                        ComposerButton(
                                            painter = painterResource(R.drawable.camera),
                                            contentDescription = "Open camera",
                                            enabled = !isEditingMessage,
                                            theme = theme,
                                        ) {
                                            openCameraCapture()
                                        }
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = ComposerBarControlSize, max = 100.dp)
                                            .clip(ComposerFieldShape)
                                            .border(
                                                1.dp,
                                                theme.composerFieldBorderColor,
                                                ComposerFieldShape,
                                            )
                                            .background(
                                                theme.composerFieldBackground,
                                                ComposerFieldShape,
                                            )
                                            .padding(horizontal = 12.dp, vertical = 11.dp),
                                        contentAlignment = Alignment.CenterStart,
                                    ) {
                                        BasicTextField(
                                            value = draft,
                                            onValueChange = { draft = it; onTyping() },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .focusRequester(composerFocusRequester),
                                            enabled = true,
                                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                                color = theme.incomingTextColor,
                                                fontSize = 14.sp,
                                                lineHeight = 20.sp,
                                            ),
                                            cursorBrush = SolidColor(theme.accentColor),
                                            keyboardOptions = KeyboardOptions(
                                                capitalization = KeyboardCapitalization.Sentences,
                                            ),
                                            maxLines = 4,
                                            decorationBox = { field ->
                                                Box(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    contentAlignment = Alignment.CenterStart,
                                                ) {
                                                    if (draft.isEmpty()) {
                                                        Text(
                                                            text = if (pendingMedia.isNotEmpty() || pendingDocuments.isNotEmpty()) {
                                                                "Add a caption…"
                                                            } else {
                                                                composerPlaceholder
                                                            },
                                                            color = theme.incomingTimestampColor,
                                                            fontSize = 14.sp,
                                                            lineHeight = 20.sp,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                    }
                                                    field()
                                                }
                                            },
                                        )
                                    }
                                    Spacer(Modifier.width(10.dp))
                                }
                            }
                        }
                    }
                    if (!isVoiceRecordingLocked) {
                        if (canSend && !isVoiceRecorderActive) {
                            ComposerButton(
                                icon = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Send",
                                enabled = true,
                                theme = theme,
                                onClick = ::submit,
                            )
                        } else if (showsVoiceRecorder || isVoiceRecorderActive) {
                            VoiceMicButton(
                                theme = theme,
                                enabled = true,
                                isActive = isVoiceRecorderActive,
                                onGestureActiveChanged = { isVoiceGestureActive = it },
                                onCancelArmedChanged = { isVoiceCancelArmed = it },
                                onLockArmedChanged = { isVoiceLockArmed = it },
                                onDragOffsetChanged = { voiceDragOffset = it },
                                onVerticalDragOffsetChanged = { voiceVerticalDragOffset = it },
                                onPressStart = ::ensureRecordingPermissionAndStart,
                                onCancel = ::cancelVoiceRecording,
                                onLock = { isVoiceRecordingLocked = true },
                                onFinish = ::finishVoiceRecording,
                            )
                        } else {
                            ComposerButton(
                                icon = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Send",
                                enabled = false,
                                theme = theme,
                                onClick = ::submit,
                            )
                        }
                    }
                }
            }
            }
        }
        }
        }

        // iOS: overlay on the full chat surface, bottomTrailing, 66pt above the mic.
        VoiceSlideToLockPad(
            theme = theme,
            isLockArmed = isVoiceLockArmed,
            visible = isVoiceRecorderActive && !isVoiceRecordingLocked,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .imePadding()
                .navigationBarsPadding()
                .padding(end = 14.dp, bottom = lockPadBottom),
        )

        if (isCameraPresented) {
            ChatCameraCaptureDialog(
                theme = theme,
                showsVideoAttachments = showsVideoAttachments,
                sessionKey = cameraSessionKey,
                onDismiss = { isCameraPresented = false },
                onCaptured = ::submitCameraCapture,
            )
        }

        if (galleryReviewItems.isNotEmpty()) {
            GalleryMediaReviewDialog(
                theme = theme,
                items = galleryReviewItems,
                onDismiss = { galleryReviewItems = emptyList() },
                onRemove = { removed ->
                    galleryReviewItems = galleryReviewItems.filter { it.id != removed.id }
                },
                onSend = ::submitGalleryReview,
            )
        }

        voiceRecorderAlert?.let { (title, message) ->
            AlertDialog(
                onDismissRequest = { voiceRecorderAlert = null },
                title = { Text(title) },
                text = { Text(message) },
                confirmButton = {
                    TextButton(onClick = { voiceRecorderAlert = null }) {
                        Text("OK")
                    }
                },
            )
        }
    }
}

@Composable
private fun EditingComposerPreview(
    message: ChatMessage,
    theme: ChatTheme,
    onCancel: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(theme.composerBarColor)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier
                .width(5.dp)
                .height(44.dp)
                .background(theme.accentColor, RoundedCornerShape(2.dp)),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = "Editing message",
                color = theme.accentColor,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = message.text,
                color = theme.incomingTextColor.copy(alpha = 0.9f),
                fontSize = 15.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = Icons.Default.Close,
            contentDescription = null,
            tint = theme.incomingTimestampColor,
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.06f))
                .clickable(onClick = onCancel)
                .semantics { contentDescription = "Cancel edit" },
        )
    }
}

@Composable
private fun MessageSelectionToolbar(
    count: Int,
    canEdit: Boolean,
    canDelete: Boolean,
    theme: ChatTheme,
    onCancel: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(theme.composerBarColor)
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .heightIn(min = 44.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "Cancel",
            color = theme.accentColor,
            fontWeight = FontWeight.Medium,
            modifier = Modifier
                .clickable(onClick = onCancel)
                .padding(vertical = 8.dp)
                .semantics { contentDescription = "Cancel selection" },
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = if (count == 1) "1 selected" else "$count selected",
            color = theme.incomingTextColor,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.weight(1f))
        if (canEdit) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(theme.accentColor)
                    .clickable(onClick = onEdit)
                    .semantics { contentDescription = "Edit message" },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = null,
                    tint = theme.accentContentColor,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        if (canDelete) {
            Icon(
                painter = painterResource(R.drawable.delete),
                contentDescription = null,
                tint = if (count == 0) theme.incomingTimestampColor.copy(alpha = 0.45f) else Color.Red,
                modifier = Modifier
                    .size(36.dp)
                    .clickable(enabled = count > 0, onClick = onDelete)
                    .padding(8.dp)
                    .semantics { contentDescription = "Delete selected messages" },
            )
        }
    }
}

@Composable
private fun ReplyComposerPreview(
    message: ChatMessage,
    theme: ChatTheme,
    attachmentResolver: AttachmentResolver,
    onCancel: () -> Unit,
) {
    val previewAttachment = message.replyPreviewAttachment()
    val title = if (message.isIncoming) {
        "Replying to ${message.senderName?.takeIf(String::isNotBlank) ?: "contact"}"
    } else {
        "Replying to yourself"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(theme.composerBarColor)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .width(5.dp)
                .height(if (previewAttachment?.isImage == true || previewAttachment?.isVideo == true) 64.dp else 44.dp)
                .background(theme.accentColor, RoundedCornerShape(2.dp)),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = title,
                color = theme.replyQuoteSenderColor(message.isIncoming),
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            ReplyPreviewLine(
                text = message.replyPreviewText(),
                attachment = previewAttachment,
                color = theme.incomingTextColor.copy(alpha = 0.9f),
                fontSize = 15.sp,
                maxLines = 2,
            )
        }
        if (previewAttachment?.isImage == true || previewAttachment?.isVideo == true) {
            ReplyAttachmentThumbnail(
                attachment = previewAttachment,
                attachmentResolver = attachmentResolver,
                size = 64.dp,
                cornerRadius = 8.dp,
            )
        }
        Icon(
            imageVector = Icons.Default.Close,
            contentDescription = null,
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.06f))
                .clickable(onClick = onCancel)
                .semantics { contentDescription = "Cancel reply" },
            tint = theme.incomingTimestampColor,
        )
    }
}


/** Show chips + enable Send immediately; do not wait on thumbnail metadata. */
private fun applyPickedMediaImmediate(
    context: android.content.Context,
    uris: List<Uri>,
    pendingMedia: MutableList<ChatMediaAttachment>,
    pendingDocuments: MutableList<Uri>,
) {
    pendingDocuments.clear()
    pendingMedia.clear()
    pendingMedia += uris.map { uri -> mediaAttachmentFromPickerUri(context, uri, enrich = false) }
}

private suspend fun enrichPendingMediaMetadata(
    context: android.content.Context,
    pendingMedia: MutableList<ChatMediaAttachment>,
) {
    val snapshot = pendingMedia.toList()
    if (snapshot.isEmpty()) return
    val enriched = withContext(Dispatchers.IO) {
        snapshot.map { item ->
            mediaAttachmentFromPickerUri(context, item.localUri, enrich = true)
        }
    }
    // Replace in place so selection order and composer focus stay stable.
    pendingMedia.clear()
    pendingMedia += enriched
}

private fun mediaAttachmentFromPickerUri(
    context: android.content.Context,
    uri: Uri,
    enrich: Boolean,
): ChatMediaAttachment {
    runCatching {
        context.contentResolver.takePersistableUriPermission(
            uri,
            android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION,
        )
    }
    val mime = context.contentResolver.getType(uri).orEmpty()
    val isVideo = mime.startsWith("video/", ignoreCase = true) ||
        (!mime.startsWith("image/", ignoreCase = true) &&
            uri.toString().contains("video", ignoreCase = true))
    val durationMillis = if (enrich && isVideo) videoDurationMillis(context, uri) else null
    val aspectRatio = if (enrich) {
        ChatMediaDimensions.aspectRatio(context, uri, isVideo = isVideo)
    } else {
        null
    }
    return ChatMediaAttachment(
        id = uri.toString(),
        mediaType = if (isVideo) MediaType.Video else MediaType.Photo,
        durationMillis = durationMillis,
        localUri = uri,
        aspectRatio = aspectRatio,
    )
}

private fun videoDurationMillis(context: android.content.Context, uri: Uri): Long? {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(context, uri)
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
    } catch (_: Exception) {
        null
    } finally {
        runCatching { retriever.release() }
    }
}

private fun handleDocumentPick(
    uris: List<Uri>,
    pendingMedia: MutableList<ChatMediaAttachment>,
    pendingDocuments: MutableList<Uri>,
    onDocumentSelection: ((List<Uri>) -> Unit)?,
) {
    pendingMedia.clear()
    if (onDocumentSelection != null) {
        pendingDocuments.clear()
        onDocumentSelection(uris)
    } else {
        pendingDocuments.clear()
        pendingDocuments += uris
    }
}

@Composable
internal fun ComposerButton(
    icon: ImageVector,
    theme: ChatTheme,
    contentDescription: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    ComposerButton(
        painter = rememberVectorPainter(icon),
        theme = theme,
        contentDescription = contentDescription,
        enabled = enabled,
        onClick = onClick,
    )
}

@Composable
internal fun ComposerButton(
    painter: Painter,
    theme: ChatTheme,
    contentDescription: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(ComposerBarControlSize)
            .semantics {
                role = Role.Button
                this.contentDescription = contentDescription
            }
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(theme.composerButtonBackgroundColor),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painter,
                contentDescription = null,
                tint = theme.composerIconColor.copy(alpha = if (enabled) 1f else 0.45f),
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

private val ComposerFieldShape = RoundedCornerShape(18.dp)
/** Matches [ComposerButton] / mic hit target so the field lines up on one row. */
private val ComposerBarControlSize = 44.dp

@Composable
internal fun PendingAttachments(
    media: List<ChatMediaAttachment>,
    documents: List<Uri>,
    theme: ChatTheme,
    onRemoveMedia: (ChatMediaAttachment) -> Unit,
    onClearDocuments: () -> Unit,
) {
    val context = LocalContext.current
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .background(theme.composerBarColor)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items(media, key = { it.id }) { item ->
            ComposerMediaChip(
                item = item,
                theme = theme,
                onRemove = { onRemoveMedia(item) },
            )
        }
        if (documents.isNotEmpty()) {
            item(key = "docs") {
                ComposerDocumentChip(
                    count = documents.size,
                    label = if (documents.size == 1)
                        documents.first().lastPathSegment ?: "Document"
                    else "${documents.size} documents",
                    theme = theme,
                    onClear = onClearDocuments,
                )
            }
        }
    }
}

@Composable
private fun ComposerMediaChip(
    item: ChatMediaAttachment,
    theme: ChatTheme,
    onRemove: () -> Unit,
) {
    val context = LocalContext.current
    val bitmap by produceState<android.graphics.Bitmap?>(null, item.id, item.localFile, item.localUri) {
        value = withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val uri = item.resolvedUri()
                if (item.localFile != null) {
                    decodeBitmapRespectingExif(context, uri, maxSide = 160)
                } else if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                    context.contentResolver.loadThumbnail(
                        uri,
                        android.util.Size(160, 160),
                        null,
                    )
                } else {
                    decodeBitmapRespectingExif(context, uri, maxSide = 160)
                }
            }.getOrNull()
        }
    }
    Box(
        modifier = Modifier
            .size(64.dp)
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
            .background(theme.thumbnailPlaceholderBackgroundColor),
    ) {
        if (bitmap != null) {
            androidx.compose.foundation.Image(
                bitmap = bitmap!!.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        }
        // Remove button
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(3.dp)
                .size(18.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.55f))
                .clickable(onClick = onRemove),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Remove",
                tint = Color.White,
                modifier = Modifier.size(11.dp),
            )
        }
    }
}

@Composable
private fun ComposerDocumentChip(
    count: Int,
    label: String,
    theme: ChatTheme,
    onClear: () -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
            .background(theme.attachmentTileBackgroundColor)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            imageVector = Icons.Default.Add,
            contentDescription = null,
            tint = theme.accentColor,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = label,
            color = theme.incomingTextColor,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 120.dp),
        )
        Box(
            modifier = Modifier
                .size(16.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.15f))
                .clickable(onClick = onClear),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Remove",
                tint = theme.incomingTextColor,
                modifier = Modifier.size(10.dp),
            )
        }
    }
}
