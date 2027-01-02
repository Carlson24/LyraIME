/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.backup

import okhttp3.HttpUrl
import org.w3c.dom.Element
import timber.log.Timber
import javax.xml.parsers.DocumentBuilderFactory

internal data class DavItem(
    val name: String,
    val isCollection: Boolean,
)

/**
 * Parses a `PROPFIND` (Depth: 1) response into its direct children.
 *
 * Hrefs are resolved against [parent], so absolute URLs, absolute paths and
 * relative paths all work, and URL-encoded names are decoded. Entries that do
 * not point to a direct child of [parent] are ignored.
 */
internal fun parsePropfind(
    xml: String,
    parent: HttpUrl,
): List<DavItem> {
    val items = mutableListOf<DavItem>()
    val seen = hashSetOf<Pair<String, Boolean>>()
    try {
        val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        val document = factory.newDocumentBuilder().parse(xml.byteInputStream())
        val responses = document.getElementsByTagNameNS("*", "response")
        val parentPath = parent.encodedPath.trimEnd('/')

        for (i in 0 until responses.length) {
            val response = responses.item(i) as? Element ?: continue
            val href = response.firstDescendant("href")?.textContent?.trim() ?: continue
            val url = parent.resolve(href) ?: continue
            if (url.host != parent.host || url.port != parent.port) continue

            val childPath = url.encodedPath.trimEnd('/')
            val prefix = "$parentPath/"
            if (!childPath.startsWith(prefix)) continue
            val relativePath = childPath.removePrefix(prefix)
            // Only direct children belong to a Depth: 1 listing.
            if (relativePath.isEmpty() || relativePath.contains('/')) continue

            val name = url.pathSegments.lastOrNull { it.isNotEmpty() } ?: continue
            if (name == "." || name == ".." || name.contains('/') || name.contains('\\')) continue

            val isCollection = response.firstDescendant("resourcetype")
                ?.firstDescendant("collection") != null
            if (seen.add(name to isCollection)) {
                items.add(DavItem(name, isCollection))
            }
        }
    } catch (e: Exception) {
        Timber.w(e, "Failed to parse PROPFIND response")
    }
    return items
}

private fun Element.firstDescendant(localName: String): Element? = getElementsByTagNameNS("*", localName).item(0) as? Element
