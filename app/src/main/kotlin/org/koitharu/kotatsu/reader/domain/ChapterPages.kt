package org.koitharu.kotatsu.reader.domain

import androidx.collection.LongSparseArray
import androidx.collection.contains
import org.koitharu.kotatsu.reader.ui.pager.ReaderPage

class ChapterPages private constructor(private val pages: ArrayDeque<ReaderPage>) : List<ReaderPage> by pages {

	// map chapterId to index in pages deque
	private val indices = LongSparseArray<IntRange>()

	constructor() : this(ArrayDeque())

	val chaptersSize: Int
		get() = indices.size()

	@Synchronized
	fun removeFirst() {
		val chapterId = pages.first().chapterId
		indices.remove(chapterId)
		var delta = 0
		while (pages.first().chapterId == chapterId) {
			pages.removeFirst()
			delta--
		}
		shiftIndices(delta)
	}

	@Synchronized
	fun removeLast() {
		val chapterId = pages.last().chapterId
		indices.remove(chapterId)
		while (pages.last().chapterId == chapterId) {
			pages.removeLast()
		}
	}

	@Synchronized
	fun addLast(id: Long, newPages: List<ReaderPage>): Boolean {
		if (id in indices) {
			return false
		}
		indices.put(id, pages.size until (pages.size + newPages.size))
		pages.addAll(newPages)
		return true
	}

	@Synchronized
	fun addFirst(id: Long, newPages: List<ReaderPage>): Boolean {
		if (id in indices) {
			return false
		}
		shiftIndices(newPages.size)
		indices.put(id, newPages.indices)
		pages.addAll(0, newPages)
		return true
	}

	@Synchronized
	fun replace(id: Long, newPages: List<ReaderPage>): Boolean {
		if (newPages.isEmpty()) {
			return false
		}
		val oldRange = indices[id] ?: return false
		val oldCount = oldRange.last - oldRange.first + 1
		val delta = newPages.size - oldCount
		val tail = if (oldRange.last + 1 < pages.size) {
			pages.subList(oldRange.last + 1, pages.size).toList()
		} else {
			emptyList()
		}
		while (pages.size > oldRange.first) {
			pages.removeLast()
		}
		pages.addAll(newPages)
		pages.addAll(tail)
		for (i in 0 until indices.size()) {
			val key = indices.keyAt(i)
			val range = indices.valueAt(i)
			if (key == id) {
				indices.setValueAt(i, oldRange.first until (oldRange.first + newPages.size))
			} else if (range.first > oldRange.last) {
				indices.setValueAt(i, range + delta)
			}
		}
		return true
	}

	@Synchronized
	fun clear() {
		indices.clear()
		pages.clear()
	}

	fun size(id: Long) = indices[id]?.run {
		endInclusive - start + 1
	} ?: 0

	fun subList(id: Long): List<ReaderPage> {
		val range = indices[id] ?: return emptyList()
		return pages.subList(range.first, range.last + 1)
	}

	operator fun contains(chapterId: Long) = chapterId in indices

	private fun shiftIndices(delta: Int) {
		for (i in 0 until indices.size()) {
			val range = indices.valueAt(i)
			indices.setValueAt(i, range + delta)
		}
	}

	private operator fun IntRange.plus(delta: Int): IntRange {
		return IntRange(start + delta, endInclusive + delta)
	}
}
