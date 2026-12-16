package com.gitwizard

import java.util.Collections

/** When it is full, it drops the entry you did not use for the longest time. */
internal fun <K, V> lruCache(maxSize: Int): MutableMap<K, V> = Collections.synchronizedMap(
    object : LinkedHashMap<K, V>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<K, V>) = size > maxSize
    },
)
