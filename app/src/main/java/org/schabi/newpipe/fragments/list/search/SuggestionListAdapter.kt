/*
 * SPDX-FileCopyrightText: 2017-2025 NewPipe contributors <https://newpipe.net>
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package org.schabi.newpipe.fragments.list.search

import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import org.schabi.newpipe.R
import org.schabi.newpipe.databinding.ItemSearchSuggestionBinding
import org.schabi.newpipe.fragments.list.search.SuggestionListAdapter.SuggestionItemHolder

class SuggestionListAdapter :
    ListAdapter<SuggestionItem, SuggestionItemHolder>(SuggestionItemCallback()) {

    var listener: OnSuggestionItemSelected? = null

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SuggestionItemHolder {
        return SuggestionItemHolder(
            ItemSearchSuggestionBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        )
    }

    override fun onBindViewHolder(holder: SuggestionItemHolder, position: Int) {
        val currentItem = getItem(position)
        holder.updateFrom(currentItem)
        holder.binding.suggestionSearch.setOnClickListener {
            listener?.onSuggestionItemSelected(currentItem)
        }
        holder.binding.suggestionSearch.setOnLongClickListener {
            listener?.onSuggestionItemLongClick(currentItem)
            true
        }
        // FlipPipe: no long-press on a flip phone; Menu, * or Del on a
        // focused suggestion runs the long-press action (delete from
        // search history, for history items).
        holder.binding.suggestionSearch.setOnKeyListener { view, keyCode, event ->
            val isContextKey = keyCode == KeyEvent.KEYCODE_MENU ||
                keyCode == KeyEvent.KEYCODE_STAR ||
                keyCode == KeyEvent.KEYCODE_DEL
            if (event.action == KeyEvent.ACTION_DOWN && isContextKey &&
                event.repeatCount == 0
            ) {
                view.performLongClick()
            } else if (event.action == KeyEvent.ACTION_DOWN && isContextKey) {
                // FlipPipe: swallow auto-repeats of a held Menu/*/Del.
                true
            } else {
                false
            }
        }
        holder.binding.suggestionInsert.setOnClickListener {
            listener?.onSuggestionItemInserted(currentItem)
        }
    }

    interface OnSuggestionItemSelected {
        fun onSuggestionItemSelected(item: SuggestionItem)

        fun onSuggestionItemInserted(item: SuggestionItem)

        fun onSuggestionItemLongClick(item: SuggestionItem)
    }

    class SuggestionItemHolder(val binding: ItemSearchSuggestionBinding) :
        RecyclerView.ViewHolder(binding.getRoot()) {
        fun updateFrom(item: SuggestionItem) {
            binding.itemSuggestionIcon.setImageResource(
                if (item.fromHistory) {
                    R.drawable.ic_history
                } else {
                    R.drawable.ic_search
                }
            )
            binding.itemSuggestionQuery.text = item.query
        }
    }

    private class SuggestionItemCallback : DiffUtil.ItemCallback<SuggestionItem>() {
        override fun areItemsTheSame(oldItem: SuggestionItem, newItem: SuggestionItem): Boolean {
            return oldItem.fromHistory == newItem.fromHistory && oldItem.query == newItem.query
        }

        override fun areContentsTheSame(oldItem: SuggestionItem, newItem: SuggestionItem): Boolean {
            return true // items' contents never change; the list of items themselves does
        }
    }
}
