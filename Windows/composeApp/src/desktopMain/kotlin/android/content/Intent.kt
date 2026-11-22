package android.content

import android.net.Uri

/**
 * Desktop stand-in for `android.content.Intent`. It carries exactly the fields
 * the ported UI and utility code use; executing it is `DesktopHost.startIntent`.
 */
class Intent {

    private var actionValue: String? = null
    private var dataValue: Uri? = null
    private var typeValue: String? = null
    private var packageValue: String? = null

    var flags: Int = 0
    val categories: MutableList<String> = mutableListOf()

    private val extras = HashMap<String, Any?>()
    private val stringLists = HashMap<String, ArrayList<String>>()

    constructor()

    constructor(action: String?, data: Uri? = null) {
        actionValue = action
        dataValue = data
    }

    fun getAction(): String? = actionValue
    fun setAction(action: String?): Intent {
        actionValue = action
        return this
    }

    fun getData(): Uri? = dataValue
    fun setData(data: Uri?): Intent {
        dataValue = data
        return this
    }

    fun getType(): String? = typeValue
    fun setType(type: String?): Intent {
        typeValue = type
        return this
    }

    fun setDataAndType(data: Uri?, type: String?): Intent {
        dataValue = data
        typeValue = type
        return this
    }

    fun getPackage(): String? = packageValue
    fun setPackage(packageName: String?): Intent {
        packageValue = packageName
        return this
    }

    fun addFlags(flags: Int): Intent {
        this.flags = this.flags or flags
        return this
    }

    fun addCategory(category: String): Intent {
        categories += category
        return this
    }

    fun putExtra(name: String, value: String?): Intent { extras[name] = value; return this }
    fun putExtra(name: String, value: Boolean): Intent { extras[name] = value; return this }
    fun putExtra(name: String, value: Int): Intent { extras[name] = value; return this }
    fun putExtra(name: String, value: Long): Intent { extras[name] = value; return this }
    fun putExtra(name: String, value: Float): Intent { extras[name] = value; return this }
    fun putExtra(name: String, value: Uri?): Intent { extras[name] = value; return this }
    fun putExtra(name: String, value: CharSequence?): Intent { extras[name] = value?.toString(); return this }
    fun putExtra(name: String, value: Intent?): Intent { extras[name] = value; return this }

    fun putStringArrayListExtra(name: String, value: ArrayList<String>?): Intent {
        if (value == null) stringLists.remove(name) else stringLists[name] = value
        return this
    }

    fun getStringExtra(name: String): String? = extras[name] as? String
    fun getIntentExtra(name: String): Intent? = extras[name] as? Intent
    fun getBooleanExtra(name: String, defValue: Boolean): Boolean = extras[name] as? Boolean ?: defValue
    fun getIntExtra(name: String, defValue: Int): Int = extras[name] as? Int ?: defValue
    fun getLongExtra(name: String, defValue: Long): Long = extras[name] as? Long ?: defValue
    fun getStringArrayListExtra(name: String): ArrayList<String>? = stringLists[name]
    fun hasExtra(name: String): Boolean = extras.containsKey(name) || stringLists.containsKey(name)

    companion object {
        const val ACTION_MAIN = "android.intent.action.MAIN"
        const val ACTION_VIEW = "android.intent.action.VIEW"
        const val ACTION_SEND = "android.intent.action.SEND"
        const val ACTION_SENDTO = "android.intent.action.SENDTO"
        const val ACTION_CHOOSER = "android.intent.action.CHOOSER"
        const val CATEGORY_LAUNCHER = "android.intent.category.LAUNCHER"
        const val EXTRA_TEXT = "android.intent.extra.TEXT"
        const val EXTRA_STREAM = "android.intent.extra.STREAM"
        const val EXTRA_TITLE = "android.intent.extra.TITLE"
        const val FLAG_ACTIVITY_NEW_TASK = 0x10000000
        const val FLAG_GRANT_READ_URI_PERMISSION = 0x00000001

        fun createChooser(target: Intent, title: CharSequence?): Intent =
            Intent(ACTION_CHOOSER).putExtra(EXTRA_TITLE, title).putExtra("android.intent.extra.INTENT", target)
    }
}
