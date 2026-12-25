package ua.com.merchik.merchik.dialogs.features

import android.app.Activity
import android.content.Context
import android.text.Html
import android.text.Spanned
import android.util.Log
import android.view.ViewGroup
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.AnnotatedString
import ua.com.merchik.merchik.Activities.Features.ui.theme.MerchikTheme
import ua.com.merchik.merchik.ViewHolders.Clicks
import ua.com.merchik.merchik.dialogs.features.dialogMessage.DialogStatus
import ua.com.merchik.merchik.dialogs.features.dialogMessage.MessageDialog
import ua.com.merchik.merchik.dialogs.features.dialogMessage.MessageDialogChoice
import ua.com.merchik.merchik.dialogs.features.dialogMessage.MessageDialogNumberInput
import ua.com.merchik.merchik.dialogs.features.dialogMessage.MessageDialogSingleChoice

class MessageDialogBuilder(private val context: Activity) {

    private var title: String? = ""
    private var subTitle: String? = ""
    private var message: String = ""
    private var messageAnnotated: AnnotatedString? = null
    private var status: DialogStatus = DialogStatus.NORMAL
    private var okButtonName: String = "OK"
    private var onConfirmAction: (() -> Unit)? = null
    private var cancelButtonName: String = "Скасувати"
    private var singleConfirmFirst = false
    private var onCancelAction: (() -> Unit?)? = null
    private var showCheckbox: Boolean = false
    private var checkboxPrefKey: String = "not_show_again"

    private val isDialogVisible = mutableStateOf(false)
    private val numberInput = mutableStateOf<MessageDialogNumberInput?>(null)
    private val singleChoice = mutableStateOf<MessageDialogSingleChoice?>(null)
    private var singleChoiceHint: String? = null

    private var onDismissListener: (() -> Unit)? = null
    private var onShownListener: Runnable? = null
    private var cancelable: Boolean = true
    private var showCloseButton: Boolean = true
    private var exitConfirmMessage: String =
        "Приложение будет закрыто. Завершить работу?"

    private var onTextLinkClick: ((String) -> Unit)? = null

    fun setTitle(title: String?) = apply { this.title = title }
    fun setSubTitle(subTitle: String?) = apply { this.subTitle = subTitle }

    fun setMessage(message: String) = apply {
        this.message = message
        this.messageAnnotated = null          // строка имеет приоритет, если не задавали спан отдельно
    }

    // NEW: передать SpannableString / Spanned / CharSequence

    fun setAnnotatedMessage(text: AnnotatedString) = apply {
        this.messageAnnotated = text
    }

    fun setStatus(status: DialogStatus) = apply { this.status = status }

    @JvmOverloads
    fun setNumberInput(
        label: String,
        maxValue: Long,
        validationMessage: String,
        suffix: String = "",
        maxValueMessage: String = validationMessage
    ) = apply {
        numberInput.value = MessageDialogNumberInput(
            label = label,
            maxValue = maxValue,
            validationMessage = validationMessage,
            suffix = suffix,
            maxValueMessage = maxValueMessage,
            onValueChange = { value ->
                numberInput.value = numberInput.value?.copy(value = value)
            }
        )
    }

    fun getNumberInputValue(): Long? = numberInput.value?.number

    fun setSingleChoice(
        options: List<MessageDialogChoice>,
        selectedKey: String?,
        selectionHint: String? = null,
        onSelected: (String) -> Unit
    ) = apply {
        singleChoiceHint = selectionHint
        singleChoice.value = MessageDialogSingleChoice(options, selectedKey) { key ->
            singleChoice.value = singleChoice.value?.copy(selectedKey = key)
            onSelected(key)
        }
    }

    fun setOnConfirmAction(actionConfirm: (() -> Unit)?) =
        apply { this.onConfirmAction = actionConfirm }

    fun setOnConfirmAction(okButtonName: String, action: (() -> Unit)?) =
        apply {
            this.okButtonName = okButtonName
            this.onConfirmAction = action
        }

    fun setOnCancelAction(actionCancel: (() -> Unit?)?) =
        apply { this.onCancelAction = actionCancel }

    /** Selects the left slot for a lone confirm button. A pair always ends with confirm. */
    fun setConfirmButtonFirst(first: Boolean) = apply { singleConfirmFirst = first }

    fun setOnCancelAction(cancelButtonName: String, action: (() -> Unit)?) =
        apply {
            this.cancelButtonName = cancelButtonName
            this.onCancelAction = action
        }

    fun setShowCheckbox(show: Boolean, prefKey: String = "not_show_again") = apply {
        showCheckbox = show
        checkboxPrefKey = prefKey
    }

    fun setCancelable(cancelable: Boolean) = apply {
        this.cancelable = cancelable
    }

    fun setShowCloseButton(show: Boolean) = apply {
        this.showCloseButton = show
    }

    fun setExitConfirmMessage(message: String) = apply {
        this.exitConfirmMessage = message
    }

    fun setOnDismissListener(listener: (() -> Unit)?) = apply {
        this.onDismissListener = listener
    }

    fun setOnDismissListener(listener: DialogDismissListener?) = apply {
        this.onDismissListener = { listener?.onDismiss() }
    }

    fun setOnShownListener(listener: Runnable) = apply { onShownListener = listener }

    fun setOnTextLinkClick(onTextClicked: (() -> Unit)?) =
        apply { this.onTextLinkClick = onTextClicked?.let { callback -> { _ -> callback() } } }

    fun setOnMessageLinkClick(listener: (String) -> Unit) = apply { onTextLinkClick = listener }


    private fun internalDismiss() {
        if (!isDialogVisible.value) return
        isDialogVisible.value = false
        onDismissListener?.invoke()
    }

    private fun showExitConfirmDialog() {
        MessageDialogBuilder(context)
            .setTitle("Выход из приложения")
            .setStatus(DialogStatus.ERROR)
            .setMessage(exitConfirmMessage)
            .setOnConfirmAction("Да") {
                context.finishAffinity()
            }
            .setOnCancelAction("Скасувати") { }
            .show()
    }

    fun show() {
        val sharedPref = context.getSharedPreferences(context.packageName, Context.MODE_PRIVATE)

        if (showCheckbox && sharedPref.getBoolean(checkboxPrefKey, false)) {
            onConfirmAction?.invoke()
            return
        }

        isDialogVisible.value = true

        val composeView = ComposeView(context).apply {
            setContent {
                MerchikTheme {
                    if (isDialogVisible.value) {
                        MessageDialog(
                            title = title,
                            subTitle = subTitle,
                            message = message,
                            onDismiss = {
                                if (cancelable) {
                                    internalDismiss()
                                } else {
                                    // игнорируем back/клик мимо
                                }
                            },
                            onCloseClick = {
                                if (cancelable) {
                                    internalDismiss()
                                } else {
                                    showExitConfirmDialog()
                                }
                            },
                            okButtonName = okButtonName,
                            confirmButtonFirst = singleConfirmFirst,
                            onConfirmAction = if (onConfirmAction == null) null else {
                                {
                                    onConfirmAction?.invoke()
                                    internalDismiss()
                                }
                            },
                            cancelButtonName = cancelButtonName,
                            onCancelAction = if (onCancelAction == null) null else {
                                {
                                    onCancelAction?.invoke()
                                    internalDismiss()
                                }
                            },
                            status = status,
                            numberInput = numberInput.value,
                            singleChoice = singleChoice.value,
                            singleChoiceHint = singleChoiceHint,
                            showCheckbox = showCheckbox,
                            onCheckboxChanged = { checked ->
                                sharedPref.edit().putBoolean(checkboxPrefKey, checked).apply()
                            },
                            dismissOnBackPress = cancelable,
                            dismissOnClickOutside = cancelable,
                            showCloseButton = showCloseButton,
                            onTextLinkClick = onTextLinkClick,
                            onShown = onShownListener?.let { it::run }
                        )
                    }
                }
            }
        }

        context.findViewById<ViewGroup>(android.R.id.content).addView(composeView)
    }

    fun isShowing(): Boolean = isDialogVisible.value

    fun dismiss() {
        internalDismiss()
    }
}

fun interface DialogDismissListener {
    fun onDismiss()
}

fun interface XButtonClicked {
    fun onDismiss()
}
