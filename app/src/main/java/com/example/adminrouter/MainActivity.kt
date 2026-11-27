package com.example.adminrouter

import android.annotation.SuppressLint
import android.app.AlertDialog
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.webkit.HttpAuthHandler
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.WebViewDatabase
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private lateinit var etUrl: EditText
    private lateinit var btnGo: Button
    private lateinit var tvStatus: TextView
    private lateinit var btnTargetLogin: TextView

    private lateinit var btnDevices: TextView
    private lateinit var btnPages: TextView
    private lateinit var btnTranslate: TextView
    private lateinit var btnSettings: TextView

    private var userList = mutableListOf("admin")
    private var passList = mutableListOf("admin", "1234", "12345678", "password", "admin123")

    private var isRunning = false
    private var useManualPointer = false
    private var isSingleMode = true
    private var fixedUserValue = "admin"
    private var attemptWaitMs = 1700L

    private val handler = Handler(Looper.getMainLooper())
    private var combinations = mutableListOf<Pair<String, String>>()
    private var currentIndex = 0
    private var initialUrl = ""

    private var pendingHttpAuthHandler: HttpAuthHandler? = null
    private var activeToggleBtn: Button? = null
    private var pickingUsersFile = false

    private val filePickerLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let {
            val lines = readLinesFromUri(it)
            if (lines.isNotEmpty()) {
                if (pickingUsersFile) {
                    userList = lines.toMutableList()
                    Toast.makeText(this, "تم تحميل ${userList.size} يوزر", Toast.LENGTH_SHORT).show()
                } else {
                    passList = lines.toMutableList()
                    Toast.makeText(this, "تم تحميل ${passList.size} باسورد", Toast.LENGTH_SHORT).show()
                }
            } else {
                Toast.makeText(this, "الملف فارغ", Toast.LENGTH_SHORT).show()
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        initViews()
        setupWebView()
        setupDraggableTarget()
        setupListeners()
    }

    private fun initViews() {
        webView = findViewById(R.id.webView)
        etUrl = findViewById(R.id.etUrl)
        btnGo = findViewById(R.id.btnGo)
        tvStatus = findViewById(R.id.tvStatus)
        btnTargetLogin = findViewById(R.id.btnTargetLogin)

        btnDevices = findViewById(R.id.btnDevices)
        btnPages = findViewById(R.id.btnPages)
        btnTranslate = findViewById(R.id.btnTranslate)
        btnSettings = findViewById(R.id.btnSettings)
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupWebView() {
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            builtInZoomControls = true
            displayZoomControls = false
            useWideViewPort = true
            loadWithOverviewMode = true
        }
        webView.webChromeClient = WebChromeClient()
        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                url?.let { etUrl.setText(it) }
            }

            override fun onReceivedHttpAuthRequest(
                view: WebView?,
                authHandler: HttpAuthHandler?,
                host: String?,
                realm: String?
            ) {
                pendingHttpAuthHandler = authHandler
                if (isRunning && currentIndex < combinations.size && authHandler != null) {
                    val (u, p) = combinations[currentIndex]
                    val finalUser = if (u.isEmpty()) "admin" else u
                    authHandler.proceed(finalUser, p)
                    pendingHttpAuthHandler = null
                    handler.postDelayed({
                        if (isRunning) verifyLoginResult(finalUser, p)
                    }, attemptWaitMs)
                } else {
                    authHandler?.cancel()
                }
            }
        }
        webView.loadUrl(etUrl.text.toString())
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupDraggableTarget() {
        var dX = 0f
        var dY = 0f
        btnTargetLogin.setOnTouchListener { view, event ->
            val parent = view.parent as View
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    dX = view.x - event.rawX
                    dY = view.y - event.rawY
                }
                MotionEvent.ACTION_MOVE -> {
                    var newX = event.rawX + dX
                    var newY = event.rawY + dY
                    newX = newX.coerceIn(0f, (parent.width - view.width).toFloat().coerceAtLeast(0f))
                    newY = newY.coerceIn(0f, (parent.height - view.height).toFloat().coerceAtLeast(0f))
                    view.x = newX
                    view.y = newY
                }
            }
            true
        }
    }

    private fun setupListeners() {
        btnGo.setOnClickListener {
            var url = etUrl.text.toString().trim()
            if (!url.startsWith("http://") && !url.startsWith("https://")) {
                url = "http://$url"
            }
            webView.loadUrl(url)
        }

        btnDevices.setOnClickListener {
            val commonRouters = arrayOf(
                "http://192.168.0.1/",
                "http://192.168.1.1/",
                "http://192.168.1.5/",
                "http://192.168.8.1/",
                "http://192.168.10.10/",
                "http://192.168.100.1/"
            )
            AlertDialog.Builder(this)
                .setTitle("عناوين الراوترات الشائعة")
                .setItems(commonRouters) { _, which ->
                    etUrl.setText(commonRouters[which])
                    webView.loadUrl(commonRouters[which])
                }
                .show()
        }

        btnPages.setOnClickListener {
            val pages = arrayOf("رجوع للخلف", "تقدم للأمام", "تحديث الصفحة")
            AlertDialog.Builder(this)
                .setTitle("الصفحات")
                .setItems(pages) { _, which ->
                    when (which) {
                        0 -> if (webView.canGoBack()) webView.goBack()
                        1 -> if (webView.canGoForward()) webView.goForward()
                        2 -> webView.reload()
                    }
                }
                .show()
        }

        btnTranslate.setOnClickListener {
            val translateJs = """
                (function() {
                    document.documentElement.setAttribute('dir', 'rtl');
                    document.body.style.direction = 'rtl';
                })();
            """.trimIndent()
            webView.evaluateJavascript(translateJs, null)
            Toast.makeText(this, "تم ضبط اتجاه الصفحة للعربية", Toast.LENGTH_SHORT).show()
        }

        btnSettings.setOnClickListener {
            showPropertiesDialog()
        }
    }

    private fun showPropertiesDialog() {
        val dialogView = layoutInflater.inflate(R.layout.dialog_properties, null)
        val rbAutoClick = dialogView.findViewById<RadioButton>(R.id.rbAutoClick)
        val rbManualPointer = dialogView.findViewById<RadioButton>(R.id.rbManualPointer)
        val rbSingleField = dialogView.findViewById<RadioButton>(R.id.rbSingleField)
        val rbDualField = dialogView.findViewById<RadioButton>(R.id.rbDualField)
        val etFixedUser = dialogView.findViewById<EditText>(R.id.etFixedUser)

        val rbSpeedSlow = dialogView.findViewById<RadioButton>(R.id.rbSpeedSlow)
        val rbSpeedNormal = dialogView.findViewById<RadioButton>(R.id.rbSpeedNormal)
        val rbSpeedFast = dialogView.findViewById<RadioButton>(R.id.rbSpeedFast)

        val btnLoadPass = dialogView.findViewById<Button>(R.id.btnLoadPass)
        val btnLoadUsers = dialogView.findViewById<Button>(R.id.btnLoadUsers)
        val btnToggleTest = dialogView.findViewById<Button>(R.id.btnToggleTest)

        rbAutoClick.isChecked = !useManualPointer
        rbManualPointer.isChecked = useManualPointer

        rbSingleField.isChecked = isSingleMode
        rbDualField.isChecked = !isSingleMode
        etFixedUser.setText(fixedUserValue)
        etFixedUser.visibility = if (isSingleMode) View.VISIBLE else View.GONE

        when (attemptWaitMs) {
            2600L -> rbSpeedSlow.isChecked = true
            1000L -> rbSpeedFast.isChecked = true
            else -> rbSpeedNormal.isChecked = true
        }

        rbManualPointer.setOnCheckedChangeListener { _, isChecked ->
            btnTargetLogin.visibility = if (isChecked) View.VISIBLE else View.GONE
        }

        rbSingleField.setOnCheckedChangeListener { _, isChecked ->
            etFixedUser.visibility = if (isChecked) View.VISIBLE else View.GONE
        }

        btnLoadPass.setOnClickListener {
            pickingUsersFile = false
            filePickerLauncher.launch("text/*")
        }

        btnLoadUsers.setOnClickListener {
            pickingUsersFile = true
            filePickerLauncher.launch("text/*")
        }

        activeToggleBtn = btnToggleTest
        updateToggleButtonAppearance()

        val dialog = AlertDialog.Builder(this)
            .setTitle("الخصائص والاختبار")
            .setView(dialogView)
            .setNegativeButton("إغلاق") { _, _ ->
                saveDialogSettings(rbManualPointer, rbSingleField, etFixedUser, rbSpeedSlow, rbSpeedFast)
                activeToggleBtn = null
            }
            .create()

        btnToggleTest.setOnClickListener {
            saveDialogSettings(rbManualPointer, rbSingleField, etFixedUser, rbSpeedSlow, rbSpeedFast)
            if (isRunning) {
                stopTesting("تم إيقاف الاختبار يدوياً.")
            } else {
                startTesting()
                dialog.dismiss()
            }
        }

        dialog.show()
    }

    private fun saveDialogSettings(
        rbManualPointer: RadioButton,
        rbSingleField: RadioButton,
        etFixedUser: EditText,
        rbSpeedSlow: RadioButton,
        rbSpeedFast: RadioButton
    ) {
        useManualPointer = rbManualPointer.isChecked
        btnTargetLogin.visibility = if (useManualPointer) View.VISIBLE else View.GONE

        isSingleMode = rbSingleField.isChecked
        fixedUserValue = etFixedUser.text.toString().trim()
        attemptWaitMs = when {
            rbSpeedSlow.isChecked -> 2600L
            rbSpeedFast.isChecked -> 1000L
            else -> 1700L
        }
    }

    private fun updateToggleButtonAppearance() {
        activeToggleBtn?.let { btn ->
            if (isRunning) {
                btn.text = "إيقاف الاختبار"
                btn.setBackgroundColor(Color.parseColor("#C62828"))
            } else {
                btn.text = "بدء الاختبار"
                btn.setBackgroundColor(Color.parseColor("#2E7D32"))
            }
        }
    }

    private fun startTesting() {
        combinations.clear()
        if (isSingleMode) {
            for (pass in passList) {
                combinations.add(Pair(fixedUserValue, pass))
            }
        } else {
            for (user in userList) {
                for (pass in passList) {
                    combinations.add(Pair(user, pass))
                }
            }
        }

        if (combinations.isEmpty()) {
            Toast.makeText(this, "القائمة فارغة!", Toast.LENGTH_SHORT).show()
            return
        }

        WebViewDatabase.getInstance(this).clearHttpAuthUsernamePassword()
        isRunning = true
        currentIndex = 0
        initialUrl = webView.url ?: ""
        updateToggleButtonAppearance()
        runNextAttempt()
    }

    private fun stopTesting(reason: String) {
        isRunning = false
        handler.removeCallbacksAndMessages(null)
        pendingHttpAuthHandler?.cancel()
        pendingHttpAuthHandler = null
        updateToggleButtonAppearance()
        tvStatus.text = reason
    }

    private fun runNextAttempt() {
        if (!isRunning) return

        if (currentIndex >= combinations.size) {
            stopTesting("انتهى الفحص بالكامل دون تطابق.")
            return
        }

        val (user, pass) = combinations[currentIndex]
        val attemptNum = currentIndex + 1
        tvStatus.text = "($attemptNum/${combinations.size}) User: $user | Pass: $pass"

        val safeUserJson = JSONObject.quote(user)
        val safePassJson = JSONObject.quote(pass)
        val autoSubmitJs = if (!useManualPointer) "true" else "false"

        val jsFillAndSubmit = """
            (function() {
                var uVal = $safeUserJson;
                var pVal = $safePassJson;
                var shouldAutoSubmit = $autoSubmitJs;

                function setNativeValue(element, value) {
                    if (!element) return;
                    element.focus();
                    element.value = value;
                    element.dispatchEvent(new Event('input', { bubbles: true }));
                    element.dispatchEvent(new Event('change', { bubbles: true }));
                    element.dispatchEvent(new KeyboardEvent('keyup', { bubbles: true, key: 'a', code: 'KeyA' }));
                }

                function triggerAutoLogin(doc, passInput) {
                    if (!shouldAutoSubmit || !doc) return;
                    var keywords = ['login', 'log in', 'signin', 'sign in', 'submit', 'ok', 'enter', 'دخول', 'تسجيل'];
                    var candidates = doc.querySelectorAll('button, input[type="submit"], input[type="button"], a[role="button"]');
                    for (var i = 0; i < candidates.length; i++) {
                        var el = candidates[i];
                        var style = window.getComputedStyle(el);
                        if (!style || style.display === 'none' || style.visibility === 'hidden') continue;
                        var txt = ((el.innerText || el.value || el.title || el.id || '') + '').toLowerCase().trim();
                        var matched = (el.type === 'submit');
                        if (!matched) {
                            for (var k = 0; k < keywords.length; k++) {
                                if (txt.includes(keywords[k])) { matched = true; break; }
                            }
                        }
                        if (matched) {
                            el.focus();
                            el.dispatchEvent(new MouseEvent('mousedown', { bubbles: true }));
                            el.click();
                            el.dispatchEvent(new MouseEvent('mouseup', { bubbles: true }));
                            return;
                        }
                    }
                    if (passInput) {
                        passInput.dispatchEvent(new KeyboardEvent('keydown', { bubbles: true, key: 'Enter', code: 'Enter', keyCode: 13 }));
                        passInput.dispatchEvent(new KeyboardEvent('keyup', { bubbles: true, key: 'Enter', code: 'Enter', keyCode: 13 }));
                        if (passInput.form) {
                            try { passInput.form.submit(); } catch(e) {}
                        }
                    }
                }

                function processDoc(doc) {
                    if (!doc) return false;
                    var passField = doc.querySelector('input[type="password"]');
                    if (!passField) return false;
                    var textFields = doc.querySelectorAll('input[type="text"], input[type="email"], input:not([type])');
                    var userField = null;
                    for (var i = 0; i < textFields.length; i++) {
                        var st = window.getComputedStyle(textFields[i]);
                        if (st && st.display !== 'none' && st.visibility !== 'hidden') {
                            userField = textFields[i];
                            break;
                        }
                    }
                    if (userField && uVal !== '') {
                        setNativeValue(userField, uVal);
                    }
                    setNativeValue(passField, pVal);
                    triggerAutoLogin(doc, passField);
                    return true;
                }

                if (processDoc(document)) return "filled";
                var frames = document.querySelectorAll('iframe, frame');
                for (var f = 0; f < frames.length; f++) {
                    try {
                        var fDoc = frames[f].contentDocument || frames[f].contentWindow.document;
                        if (processDoc(fDoc)) return "filled";
                    } catch(e) {}
                }
                return "no_form";
            })();
        """.trimIndent()

        webView.evaluateJavascript(jsFillAndSubmit) { res ->
            if (!isRunning) return@evaluateJavascript

            val cleanRes = res?.replace(""", "") ?: "no_form"
            if (cleanRes == "no_form" && currentIndex > 0) {
                val prev = combinations[currentIndex - 1]
                onSuccessFound(prev.first, prev.second)
                return@evaluateJavascript
            }

            handler.postDelayed({
                if (!isRunning) return@postDelayed
                if (useManualPointer && btnTargetLogin.visibility == View.VISIBLE) {
                    simulateTouchOnTarget()
                }
                handler.postDelayed({
                    if (!isRunning) return@postDelayed
                    verifyLoginResult(user, pass)
                }, attemptWaitMs)
            }, 250)
        }
    }

    private fun simulateTouchOnTarget() {
        val targetCenterX = btnTargetLogin.x + (btnTargetLogin.width / 2f)
        val targetCenterY = btnTargetLogin.y + (btnTargetLogin.height / 2f)

        val downTime = SystemClock.uptimeMillis()
        val eventTime = SystemClock.uptimeMillis() + 40

        val downEvent = MotionEvent.obtain(
            downTime, eventTime, MotionEvent.ACTION_DOWN, targetCenterX, targetCenterY, 0
        )
        val upEvent = MotionEvent.obtain(
            downTime, eventTime + 40, MotionEvent.ACTION_UP, targetCenterX, targetCenterY, 0
        )

        webView.dispatchTouchEvent(downEvent)
        webView.dispatchTouchEvent(upEvent)

        downEvent.recycle()
        upEvent.recycle()
    }

    private fun verifyLoginResult(testedUser: String, testedPass: String) {
        val currentUrl = webView.url ?: ""

        val inspectJs = """
            (function() {
                function hasVisiblePass(doc) {
                    if (!doc) return false;
                    var inputs = doc.querySelectorAll('input[type="password"]');
                    for (var i = 0; i < inputs.length; i++) {
                        var style = window.getComputedStyle(inputs[i]);
                        if (style && style.display !== 'none' && style.visibility !== 'hidden') {
                            return true;
                        }
                    }
                    return false;
                }

                var passVisible = hasVisiblePass(document);
                var bodyText = (document.body && document.body.innerText) ? document.body.innerText : "";

                var frames = document.querySelectorAll('iframe, frame');
                for (var f = 0; f < frames.length; f++) {
                    try {
                        var fDoc = frames[f].contentDocument || frames[f].contentWindow.document;
                        if (hasVisiblePass(fDoc)) passVisible = true;
                        if (fDoc && fDoc.body && fDoc.body.innerText) {
                            bodyText += "\n" + fDoc.body.innerText;
                        }
                    } catch(e) {}
                }

                var lower = bodyText.toLowerCase();
                var failed = lower.includes("username or password is incorrect") ||
                             lower.includes("troubleshooting below") ||
                             lower.includes("incorrect password") ||
                             lower.includes("password is incorrect") ||
                             lower.includes("username or password is incorrect") ||
                             lower.includes("please try again") ||
                             lower.includes("wrong password") ||
                             lower.includes("login failed");

                return JSON.stringify({
                    passVisible: passVisible,
                    failed: failed
                });
            })();
        """.trimIndent()

        webView.evaluateJavascript(inspectJs) { rawJson ->
            if (!isRunning) return@evaluateJavascript

            val cleaned = rawJson
                ?.trim()
                ?.removeSurrounding(""")
                ?.replace("\"", """)
                ?.replace("\\", "\") ?: ""

            var passVisible = true
            var failed = false

            try {
                val obj = JSONObject(cleaned)
                passVisible = obj.optBoolean("passVisible", true)
                failed = obj.optBoolean("failed", false)
            } catch (_: Exception) {
                passVisible = true
                failed = false
            }

            if (failed) {
                WebViewDatabase.getInstance(this).clearHttpAuthUsernamePassword()
                currentIndex++
                if (initialUrl.isNotEmpty() && currentUrl != initialUrl) {
                    webView.loadUrl(initialUrl)
                    handler.postDelayed({
                        if (isRunning) runNextAttempt()
                    }, 900)
                } else {
                    runNextAttempt()
                }
                return@evaluateJavascript
            }

            val urlLooksLikeLogin = currentUrl.contains("login", ignoreCase = true) ||
                    currentUrl.contains("auth", ignoreCase = true)

            if (!passVisible && !urlLooksLikeLogin && currentUrl.isNotEmpty()) {
                onSuccessFound(testedUser, testedPass)
            } else {
                currentIndex++
                runNextAttempt()
            }
        }
    }

    private fun onSuccessFound(user: String, pass: String) {
        stopTesting("تم الدخول! User: $user | Pass: $pass")
        AlertDialog.Builder(this)
            .setTitle("تم العثور على البيانات الصحيحة")
            .setMessage("اسم المستخدم: $user\nكلمة المرور: $pass")
            .setPositiveButton("حسناً", null)
            .show()
    }

    private fun readLinesFromUri(uri: Uri): List<String> {
        val list = mutableListOf<String>()
        try {
            contentResolver.openInputStream(uri)?.use { inputStream ->
                BufferedReader(InputStreamReader(inputStream)).use { reader ->
                    var line: String?
                    while (reader.readLine().also { line = it } != null) {
                        val trimmed = line!!.trim()
                        if (trimmed.isNotEmpty()) list.add(trimmed)
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return list
    }
}