package org.schabi.newpipe.local.subscription.item

import android.view.MotionEvent
import android.view.View
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.ItemTouchHelper.DOWN
import androidx.recyclerview.widget.ItemTouchHelper.UP
import androidx.recyclerview.widget.RecyclerView
import com.xwray.groupie.viewbinding.BindableItem
import com.xwray.groupie.viewbinding.GroupieViewHolder
import org.schabi.newpipe.R
import org.schabi.newpipe.database.feed.model.FeedGroupEntity
import org.schabi.newpipe.databinding.FeedGroupReorderItemBinding
import org.schabi.newpipe.local.subscription.FeedGroupIcon
import org.schabi.newpipe.util.KeyHelper

data class FeedGroupReorderItem(
    val groupId: Long = FeedGroupEntity.GROUP_ALL_ID,
    val name: String,
    val icon: FeedGroupIcon,
    val dragCallback: ItemTouchHelper,
    // FlipPipe: Menu/* on the focused group opens move up/down;
    // reordering was drag-handle only. Receives the item view and
    // its current adapter position.
    val onContextKey: (View, Int) -> Unit = { _, _ -> }
) : BindableItem<FeedGroupReorderItemBinding>() {
    constructor(
        feedGroupEntity: FeedGroupEntity,
        dragCallback: ItemTouchHelper,
        onContextKey: (View, Int) -> Unit
    ) : this(
        feedGroupEntity.uid,
        feedGroupEntity.name,
        feedGroupEntity.icon,
        dragCallback,
        onContextKey
    )

    override fun getId(): Long {
        return when (groupId) {
            FeedGroupEntity.GROUP_ALL_ID -> super.getId()
            else -> groupId
        }
    }

    override fun getLayout(): Int = R.layout.feed_group_reorder_item

    override fun bind(viewBinding: FeedGroupReorderItemBinding, position: Int) {
        viewBinding.groupName.text = name
        viewBinding.groupIcon.setImageResource(icon.getDrawableRes())
    }

    override fun bind(viewHolder: GroupieViewHolder<FeedGroupReorderItemBinding>, position: Int, payloads: MutableList<Any>) {
        super.bind(viewHolder, position, payloads)
        viewHolder.itemView.setOnKeyListener { view, keyCode, event ->
            if (KeyHelper.isContextKey(keyCode, event)) {
                val adapterPosition = viewHolder.bindingAdapterPosition
                if (adapterPosition != RecyclerView.NO_POSITION) {
                    onContextKey(view, adapterPosition)
                    return@setOnKeyListener true
                }
            }
            false
        }
        viewHolder.binding.handle.setOnTouchListener { _, event ->
            if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                dragCallback.startDrag(viewHolder)
                return@setOnTouchListener true
            }

            false
        }
    }

    override fun getDragDirs(): Int {
        return UP or DOWN
    }

    override fun initializeViewBinding(view: View) = FeedGroupReorderItemBinding.bind(view)
}
