import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.project.byyourside.R

class ChatAdapter(
    private val messages: List<ChatMessage>,
    private val currentUserId: String
) : RecyclerView.Adapter<ChatAdapter.MessageViewHolder>() {

    inner class MessageViewHolder(val textView: TextView) : RecyclerView.ViewHolder(textView)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MessageViewHolder {
        val textView = TextView(parent.context).apply {
            setPadding(12, 8, 12, 8)
            background = ContextCompat.getDrawable(context, if (viewType == 0) R.drawable.bg_msg_user else R.drawable.bg_msg_other)
            setTextColor(ContextCompat.getColor(context, android.R.color.black))
        }
        return MessageViewHolder(textView)
    }

    override fun getItemCount(): Int = messages.size

    override fun onBindViewHolder(holder: MessageViewHolder, position: Int) {
        holder.textView.text = messages[position].text
    }

    override fun getItemViewType(position: Int): Int {
        return if (messages[position].senderId == currentUserId) 0 else 1
    }
}