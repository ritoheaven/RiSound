package app.risound.patches.soundcloud.misc.manifest

import app.risound.util.asSequence
import app.risound.util.getNode
import app.revanced.patcher.util.Document
import org.w3c.dom.Element

/**
 * Appends an element to the first element named [parentTag] and returns it. The attributes are set in the order given,
 * with their prefix (`android:name`).
 */
internal fun Document.appendElement(parentTag: String, tag: String, vararg attributes: Pair<String, String>): Element {
    val element = createElement(tag)
    attributes.forEach { (name, value) -> element.setAttribute(name, value) }
    getNode(parentTag).appendChild(element)
    return element
}

/**
 * Inserts [element] at the manifest root before the `application` element, so that permissions stay above it, or
 * appends it when the manifest has no `application`.
 */
internal fun Document.insertBeforeApplication(element: Element) {
    val manifest = getNode("manifest")
    val application = getElementsByTagName("application").item(0)
    if (application == null) manifest.appendChild(element) else manifest.insertBefore(element, application)
}

/** Adds an `activity`, `receiver` or `service` (the [tag]) to the `application` element. */
internal fun Document.addApplicationComponent(tag: String, vararg attributes: Pair<String, String>): Element =
    appendElement("application", tag, *attributes)

/** Whether the `application` element already declares a component named [name] under [tag]. */
internal fun Document.declaresApplicationComponent(tag: String, name: String): Boolean =
    (getNode("application") as Element).getElementsByTagName(tag).asSequence()
        .any { (it as Element).getAttribute("android:name") == name }
