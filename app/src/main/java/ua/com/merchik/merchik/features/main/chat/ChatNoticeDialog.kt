package ua.com.merchik.merchik.features.main.chat

import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.dp
import androidx.fragment.app.DialogFragment
import androidx.lifecycle.ViewModelProvider
import ua.com.merchik.merchik.Activities.Features.ui.theme.MerchikTheme
import ua.com.merchik.merchik.Globals

class ChatNoticeDialog : DialogFragment() {
    companion object {
        const val TAG = "chat_notice_conversation"

        fun create(chatId: Int, userId: Int, preview: Boolean) = ChatNoticeDialog().apply {
            arguments = Bundle().apply {
                putInt("chat_id", chatId)
                putInt("user_id", userId)
                putBoolean("preview", preview)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setStyle(STYLE_NO_TITLE, 0)
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): ComposeView? {
        val args = requireArguments()
        if (args.getInt("user_id") != Globals.getCurrentUserId()) {
            dismissAllowingStateLoss()
            return null
        }
        val conversation = ViewModelProvider(this)[ChatConversationViewModel::class.java]
        conversation.open(args.getInt("chat_id"), args.getBoolean("preview"))
        val host = requireActivity()
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                MerchikTheme {
                    Column(Modifier.fillMaxSize().padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.align(Alignment.End)) { ChatCloseButton { dismiss() } }
                        Box(Modifier.weight(1f).clip(RoundedCornerShape(8.dp))) {
                            ChatConversationScreen(conversation, host)
                        }
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        dialog?.window?.apply {
            setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
    }
}
