package com.mukulzar.customercare

import android.content.Intent
import android.graphics.Color
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.cardview.widget.CardView
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.engine.DiskCacheStrategy
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MessageAdapter(
    private val messages: List<Message>,
    private val currentUserId: String
) : RecyclerView.Adapter<MessageAdapter.MessageViewHolder>() {

    class MessageViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvMessage: TextView = view.findViewById(R.id.tvMessage)
        val tvTime: TextView = view.findViewById(R.id.tvTime)
        val cardView: CardView = view.findViewById(R.id.messageCard)
        val container: LinearLayout = view.findViewById(R.id.messageContainer)
        val ivTickStatus: ImageView = view.findViewById(R.id.ivTickStatus)
        val ivMessageImage: ImageView? = view.findViewById(R.id.ivMessageImage)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MessageViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_message, parent, false)
        return MessageViewHolder(view)
    }

    override fun onBindViewHolder(holder: MessageViewHolder, position: Int) {
        val msg = messages[position]
        val params = holder.cardView.layoutParams as LinearLayout.LayoutParams
        val density = holder.itemView.context.resources.displayMetrics.density

        // Handle SYSTEM messages
        if (msg.senderId.uppercase() == "SYSTEM") {
            holder.tvMessage.text = if (msg.message == "CONVO_CLOSED") "Conversation Closed" else msg.message
            holder.tvMessage.setTextColor(Color.parseColor("#757575"))
            holder.tvMessage.textSize = 12f
            holder.tvMessage.gravity = Gravity.CENTER

            val px16 = (16 * density).toInt()
            val px6 = (6 * density).toInt()
            holder.tvMessage.setPadding(px16, px6, px16, px6)

            holder.tvTime.visibility = View.GONE
            holder.ivTickStatus.visibility = View.GONE
            holder.ivMessageImage?.visibility = View.GONE

            holder.cardView.setCardBackgroundColor(Color.parseColor("#EEEEEE"))
            holder.cardView.cardElevation = 0f
            holder.cardView.radius = 15 * density

            params.width = LinearLayout.LayoutParams.WRAP_CONTENT
            params.gravity = Gravity.CENTER
            params.marginStart = 0
            params.marginEnd = 0
            val px24 = (24 * density).toInt()
            params.setMargins(0, px24, 0, px24)
            holder.cardView.layoutParams = params

            holder.container.gravity = Gravity.CENTER
            return
        }

        // Reset properties for standard messages
        holder.tvTime.visibility = View.VISIBLE
        holder.cardView.cardElevation = density
        holder.cardView.radius = 12 * density
        holder.tvMessage.textSize = 14.5f
        holder.tvMessage.setPadding(0, 0, 0, 0)
        holder.tvMessage.gravity = Gravity.START
        params.width = LinearLayout.LayoutParams.WRAP_CONTENT

        val timeFormat = SimpleDateFormat("h:mm a", Locale.getDefault())
        val date = Date(msg.timestamp)
        holder.tvTime.text = timeFormat.format(date)

        val px2 = (2 * density).toInt()

        // Handle IMAGE messages
        if (msg.messageType == "image" && !msg.imageUrl.isNullOrEmpty()) {
            holder.ivMessageImage?.visibility = View.VISIBLE

            // Load image with Glide
            Glide.with(holder.itemView.context)
                .load(msg.imageUrl)
                .diskCacheStrategy(DiskCacheStrategy.ALL)
                .placeholder(android.R.drawable.ic_menu_gallery)
                .error(android.R.drawable.ic_menu_report_image)
                .into(holder.ivMessageImage!!)

            // Click to view full image
            holder.ivMessageImage.setOnClickListener {
                val context = holder.itemView.context
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(android.net.Uri.parse(msg.imageUrl), "image/*")
                }
                try {
                    context.startActivity(intent)
                } catch (e: Exception) {
                    // If no app to view image, try browser
                    val browserIntent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse(msg.imageUrl))
                    context.startActivity(browserIntent)
                }
            }

            // Show caption if exists
            if (msg.message.isNotEmpty()) {
                holder.tvMessage.visibility = View.VISIBLE
                holder.tvMessage.text = msg.message
            } else {
                holder.tvMessage.visibility = View.GONE
            }

            // Adjust card width for images
            params.width = (280 * density).toInt()
        } else {
            // TEXT message
            holder.ivMessageImage?.visibility = View.GONE
            holder.tvMessage.visibility = View.VISIBLE
            holder.tvMessage.text = msg.message
            params.width = LinearLayout.LayoutParams.WRAP_CONTENT
        }

        // Style based on sender
        if (msg.senderId == currentUserId) {
            // Sent messages
            holder.container.gravity = Gravity.END
            params.gravity = Gravity.END
            holder.cardView.setCardBackgroundColor(Color.parseColor("#DCF8C6"))
            params.marginStart = (80 * density).toInt()
            params.marginEnd = px2
            holder.tvMessage.setTextColor(Color.BLACK)
            holder.tvTime.setTextColor(Color.parseColor("#666666"))

            holder.ivTickStatus.visibility = View.VISIBLE
            when {
                msg.read -> holder.ivTickStatus.setImageResource(R.drawable.ic_tick_blue)
                msg.delivered -> holder.ivTickStatus.setImageResource(R.drawable.ic_tick_grey)
                else -> holder.ivTickStatus.visibility = View.GONE
            }
        } else {
            // Received messages
            holder.container.gravity = Gravity.START
            params.gravity = Gravity.START
            holder.cardView.setCardBackgroundColor(Color.WHITE)
            params.marginStart = px2
            params.marginEnd = (80 * density).toInt()
            holder.tvMessage.setTextColor(Color.BLACK)
            holder.tvTime.setTextColor(Color.parseColor("#999999"))
            holder.ivTickStatus.visibility = View.GONE
        }

        params.setMargins(params.marginStart, px2, params.marginEnd, px2)
        holder.cardView.layoutParams = params

        // Animation for last message
        if (position == messages.size - 1) {
            setAnimation(holder.itemView)
        }
    }

    private fun setAnimation(view: View) {
        view.alpha = 0f
        view.scaleX = 0.8f
        view.scaleY = 0.8f
        view.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(300)
            .setInterpolator(android.view.animation.OvershootInterpolator(1.2f))
            .start()
    }

    override fun getItemCount(): Int = messages.size
}