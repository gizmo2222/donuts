package com.donuts.game

import android.content.Context
import android.graphics.Rect
import android.graphics.RectF
import android.os.Build
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityNodeProvider

/**
 * TalkBack for a view that draws everything on a canvas: each [AccessNode] the view lists becomes a
 * virtual node with its label, bounds and click. Uses the framework provider, so no extra library.
 * Call [refresh] after anything that may change the nodes; it tells TalkBack only when they did.
 * [onUse] runs whenever TalkBack moves to a node or taps one: someone is there, though nothing was touched.
 * [lead] names the node that a new scene (a panel, a card) puts the focus on, NO_ID for the scene behind it;
 * the focus goes back to where it was when that scene leaves. [onChanged] gets a pressed node whose words or
 * selection the press changed: TalkBack does not read a node again by itself.
 */
internal class CanvasAccess(
    private val host: View,
    private val onUse: () -> Unit = {},
    private val lead: () -> Int = { View.NO_ID },
    private val onChanged: (AccessNode) -> Unit = {},
    private val nodes: () -> List<AccessNode>,
) : AccessibilityNodeProvider() {

    internal var focused = View.NO_ID; private set
    internal var hovered = View.NO_ID; private set
    private var lastSig = ""
    private var lastLead = View.NO_ID
    private var away = View.NO_ID
    private val loc = IntArray(2)
    private val box = Rect()

    private fun node(id: Int): AccessNode? = nodes().firstOrNull { it.id == id }

    @Suppress("DEPRECATION")
    override fun createAccessibilityNodeInfo(virtualViewId: Int): AccessibilityNodeInfo? {
        if (virtualViewId == View.NO_ID) {
            val info = AccessibilityNodeInfo.obtain(host)
            host.onInitializeAccessibilityNodeInfo(info)
            for (n in nodes()) info.addChild(host, n.id)
            return info
        }
        val n = node(virtualViewId) ?: return null
        val info = AccessibilityNodeInfo.obtain(host, n.id)
        info.packageName = host.context.packageName
        info.className = className(n)
        info.contentDescription = n.label
        info.setParent(host)
        n.bounds.roundOut(box)
        info.setBoundsInParent(box)
        host.getLocationOnScreen(loc)
        box.offset(loc[0], loc[1])
        info.setBoundsInScreen(box)
        info.isVisibleToUser = true
        info.isEnabled = true
        info.isFocusable = true
        info.isClickable = n.clickable
        info.isSelected = n.selected
        if (Build.VERSION.SDK_INT >= 28) info.isHeading = n.heading
        if (n.press != null)
            info.addAction(AccessibilityNodeInfo.AccessibilityAction(AccessibilityNodeInfo.ACTION_CLICK, n.press))
        else if (n.clickable) info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK)
        info.isAccessibilityFocused = focused == n.id
        info.addAction(
            if (focused == n.id) AccessibilityNodeInfo.AccessibilityAction.ACTION_CLEAR_ACCESSIBILITY_FOCUS
            else AccessibilityNodeInfo.AccessibilityAction.ACTION_ACCESSIBILITY_FOCUS
        )
        return info
    }

    override fun findFocus(focus: Int): AccessibilityNodeInfo? =
        if (focus == AccessibilityNodeInfo.FOCUS_ACCESSIBILITY && focused != View.NO_ID) createAccessibilityNodeInfo(focused) else null

    override fun performAction(virtualViewId: Int, action: Int, arguments: Bundle?): Boolean {
        if (virtualViewId == View.NO_ID) return host.performAccessibilityAction(action, arguments)
        val n = node(virtualViewId) ?: return false
        return when (action) {
            AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS -> {
                if (focused == n.id) return false
                onUse()
                val old = focused
                focused = n.id
                if (old != View.NO_ID) send(old, AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUS_CLEARED)
                send(n.id, AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUSED)
                host.invalidate()
                true
            }
            AccessibilityNodeInfo.ACTION_CLEAR_ACCESSIBILITY_FOCUS -> {
                if (focused != n.id) return false
                focused = View.NO_ID
                send(n.id, AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUS_CLEARED)
                host.invalidate()
                true
            }
            AccessibilityNodeInfo.ACTION_CLICK -> {
                val act = n.act ?: return false
                onUse()
                act()
                send(n.id, AccessibilityEvent.TYPE_VIEW_CLICKED)
                refresh()
                node(n.id)?.let { if (it.label != n.label || (it.selected && !n.selected)) onChanged(it) }
                true
            }
            else -> false
        }
    }

    /** Explore by touch: the node under the finger is announced. False when touch exploration is off. */
    fun onHover(event: MotionEvent): Boolean {
        if (!exploringByTouch(host.context)) return false
        when (event.actionMasked) {
            MotionEvent.ACTION_HOVER_ENTER, MotionEvent.ACTION_HOVER_MOVE -> {
                val hit = nodes().filter { it.bounds.contains(event.x, event.y) }   // the smallest: a donut, not the board
                    .minByOrNull { it.bounds.width() * it.bounds.height() }?.id ?: View.NO_ID
                setHovered(hit)
                return hit != View.NO_ID
            }
            MotionEvent.ACTION_HOVER_EXIT -> { setHovered(View.NO_ID); return true }
        }
        return false
    }

    private fun setHovered(id: Int) {
        if (id == hovered) return
        val old = hovered
        hovered = id
        if (id != View.NO_ID) send(id, AccessibilityEvent.TYPE_VIEW_HOVER_ENTER)
        if (old != View.NO_ID) send(old, AccessibilityEvent.TYPE_VIEW_HOVER_EXIT)
    }

    /**
     * Compares the nodes with the last ones told; when they changed, TalkBack is told to read them again. When
     * a new scene came to the front, the focus moves to its [lead] node.
     */
    fun refresh() {
        val list = nodes()
        val front = lead()
        if (front != lastLead && lastLead == View.NO_ID) away = focused   // leaving the board: come back here afterwards
        val sig = signature(list)
        if (sig != lastSig) {
            lastSig = sig
            if (list.none { it.id == focused }) focused = View.NO_ID
            if (list.none { it.id == hovered }) hovered = View.NO_ID
            send(View.NO_ID, AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED)
        }
        if (front == lastLead) return
        lastLead = front
        val goal = if (front == View.NO_ID) away else front
        if (goal != View.NO_ID && exploringByTouch(host.context))
            performAction(goal, AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS, null)
    }

    @Suppress("DEPRECATION")
    private fun send(id: Int, type: Int) {
        val am = host.context.getSystemService(AccessibilityManager::class.java) ?: return
        if (!am.isEnabled) return
        val parent = host.parent ?: return
        val e = AccessibilityEvent.obtain(type)
        e.packageName = host.context.packageName
        if (id == View.NO_ID) {
            host.onInitializeAccessibilityEvent(e)
            if (type == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED)
                e.contentChangeTypes = AccessibilityEvent.CONTENT_CHANGE_TYPE_SUBTREE
        } else {
            val n = node(id)
            e.className = className(n)
            if (n != null) e.contentDescription = n.label
            e.setSource(host, id)
        }
        parent.requestSendAccessibilityEvent(host, e)
    }

    /** TalkBack says "button" for the one kind and nothing for the other. */
    private fun className(n: AccessNode?): String =
        if (n != null && n.clickable && n.press == null) "android.widget.Button" else "android.view.View"

    companion object {
        /** What TalkBack is told about: ids, words, selection and rounded bounds, never the actions. */
        fun signature(list: List<AccessNode>): String = buildString {
            for (n in list) {
                append(n.id).append('|').append(n.label).append('|').append(n.selected).append('|')
                append(n.bounds.left.toInt()).append(',').append(n.bounds.top.toInt()).append(',')
                append(n.bounds.right.toInt()).append(',').append(n.bounds.bottom.toInt()).append(';')
            }
        }
    }
}

/** A box on the canvas that TalkBack can read and, when [clickable], press. [bounds] are view pixels. */
internal fun accessNode(
    id: Int, label: String, r: RectF, act: (() -> Unit)? = null, selected: Boolean = false, heading: Boolean = false,
    press: String? = null,
) = AccessNode(id, label, RectF(r), act != null, selected, act, heading, press)

/** True while someone explores the screen with TalkBack: a finger reads, and a double-tap presses. */
internal fun exploringByTouch(context: Context): Boolean {
    val am = context.getSystemService(AccessibilityManager::class.java) ?: return false
    return am.isEnabled && am.isTouchExplorationEnabled
}
