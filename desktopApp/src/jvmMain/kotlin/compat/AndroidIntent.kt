@file:Suppress("unused", "FunctionName")

package android.content

import android.net.Uri

/** Enough of Intent for extensions that open links or share text; startActivity maps ACTION_VIEW to the system browser. */
open class Intent() {
    private var action: String? = null
    private var data: Uri? = null
    private var type: String? = null
    private var pkg: String? = null
    private val extras = LinkedHashMap<String, Any?>()
    private var flags = 0

    constructor(action: String?) : this() { this.action = action }
    constructor(action: String?, uri: Uri?) : this() { this.action = action; this.data = uri }

    open fun getAction(): String? = action
    open fun setAction(a: String?): Intent = apply { action = a }
    open fun getData(): Uri? = data
    open fun setData(u: Uri?): Intent = apply { data = u }
    open fun getDataString(): String? = data?.toString()
    open fun setType(t: String?): Intent = apply { type = t }
    open fun getType(): String? = type
    open fun setPackage(p: String?): Intent = apply { pkg = p }
    open fun getPackage(): String? = pkg
    open fun addFlags(f: Int): Intent = apply { flags = flags or f }
    open fun setFlags(f: Int): Intent = apply { flags = f }
    open fun getFlags(): Int = flags
    open fun putExtra(name: String, value: String?): Intent = apply { extras[name] = value }
    open fun putExtra(name: String, value: Int): Intent = apply { extras[name] = value }
    open fun putExtra(name: String, value: Long): Intent = apply { extras[name] = value }
    open fun putExtra(name: String, value: Boolean): Intent = apply { extras[name] = value }
    open fun putExtra(name: String, value: CharSequence?): Intent = apply { extras[name] = value?.toString() }
    open fun getStringExtra(name: String): String? = extras[name] as? String
    open fun getIntExtra(name: String, def: Int): Int = extras[name] as? Int ?: def
    open fun getBooleanExtra(name: String, def: Boolean): Boolean = extras[name] as? Boolean ?: def
    open fun hasExtra(name: String): Boolean = name in extras

    companion object {
        const val ACTION_VIEW = "android.intent.action.VIEW"
        const val ACTION_SEND = "android.intent.action.SEND"
        const val ACTION_MAIN = "android.intent.action.MAIN"
        const val EXTRA_TEXT = "android.intent.extra.TEXT"
        const val EXTRA_SUBJECT = "android.intent.extra.SUBJECT"
        const val FLAG_ACTIVITY_NEW_TASK = 0x10000000
        const val FLAG_ACTIVITY_CLEAR_TOP = 0x04000000
        @JvmStatic fun createChooser(target: Intent, title: CharSequence?): Intent = target
    }
}
