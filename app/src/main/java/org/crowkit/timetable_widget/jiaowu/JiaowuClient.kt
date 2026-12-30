package org.crowkit.timetable_widget.jiaowu

import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.crowkit.timetable_widget.data.WeekSpec
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.security.KeyFactory
import java.security.spec.X509EncodedKeySpec
import java.time.LocalDateTime
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher

/**
 * 北师大教务 SDK 的 Kotlin 版（对应 Python 版 jiaowu_sdk.JiaowuClient）。
 *
 * 与 Python 版使用相同的教务接口与请求头：
 * - 批次：`/www/zy/xsxk/xsxk_pclb`
 * - 已选课程：`/www/zy/xsxk/xk_yxkclist`
 * - 学生专业信息：`/www/zy/xsxk/hqxszy`
 * - 课程安排明细：`/www/zy/kbbp/kcapmx`
 *
 * 额外提供 [login]：通过学校统一身份认证（CAS）用用户名密码登录，
 * 流程与网页一致：获取 RSA 公钥 -> 加密用户名密码 -> secondAuth 检查 -> 提交登录表单。
 * 不保存密码，仅在内存/调用方保存登录后的 Cookie。
 *
 * 本类只依赖 OkHttp、org.json 与 JDK 标准库，可在 JVM 单元测试中直接运行。
 */
class JiaowuClient(
    host: String = DEFAULT_HOST,
    cookie: String? = null,
    private val timeoutSeconds: Long = 25L,
) {
    private val origin: String = normalizeOrigin(host)
    private val jar = Jar(cookie)
    private val client: OkHttpClient = OkHttpClient.Builder()
        .cookieJar(jar)
        .followRedirects(true)
        .followSslRedirects(true)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(timeoutSeconds, TimeUnit.SECONDS)
        .writeTimeout(timeoutSeconds, TimeUnit.SECONDS)
        .callTimeout(timeoutSeconds + 20, TimeUnit.SECONDS)
        .build()
    private val deviceId: String = UUID.randomUUID().toString().replace("-", "")

    // ------------------------------------------------------------------
    // 登录（统一身份认证 CAS）
    // ------------------------------------------------------------------

    /**
     * 使用学号和密码登录教务系统。成功后 Cookie 保存在内部 [Jar] 中，可直接调用后续接口。
     *
     * @throws JiaowuAuthenticationException 用户名密码错误、需要二次认证或登录失败
     */
    fun login(username: String, password: String) {
        val user = username.trim()
        if (user.isEmpty() || password.isEmpty()) {
            throw JiaowuValidationException("用户名和密码不能为空")
        }
        var lastMessage: String? = null
        for (attempt in 1..MAX_LOGIN_ATTEMPTS) {
            jar.clear()
            try {
                // 1. 打开教务系统入口，跟随跳转到 CAS 登录页，解析表单 action / lt / execution
                val page = execute(
                    Request.Builder().url("$SS_ORIGIN/www/public/home/cas-bnu")
                        .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                        .header("Accept-Language", "zh-CN,zh;q=0.9")
                        .header("User-Agent", USER_AGENT)
                        .get().build()
                )
                val html = page.use { it.body?.string().orEmpty() }
                // 如果 CAS 已经直接跳回教务系统并下发了 Cookie，则无需再提交表单
                if (hasSession()) return

                val action = FORM_ACTION.find(html)?.groupValues?.get(1)?.replace("&amp;", "&")
                    ?: throw JiaowuResponseException("无法解析统一身份认证登录页")
                val lt = LT_INPUT.find(html)?.groupValues?.get(1).orEmpty()
                val execution = EXECUTION_INPUT.find(html)?.groupValues?.get(1).orEmpty()

                // 2. 获取 RSA 公钥并加密用户名、密码
                val rsa = postForm("$CAS_ORIGIN/cas/rsa", emptyMap()).use {
                    parseJson(it.body?.string().orEmpty(), "$CAS_ORIGIN/cas/rsa")
                }
                val publicKey = text(rsa, "publicKey")
                if (publicKey.isEmpty()) throw JiaowuResponseException("统一身份认证未返回 RSA 公钥")
                val encryptedUser = rsaEncrypt(publicKey, user)
                val encryptedPassword = rsaEncrypt(publicKey, password)

                // 3. 校验是否需要二次认证（短信 / 微信）
                val second = postForm(
                    "$CAS_ORIGIN/cas/secondAuth",
                    mapOf(
                        "method" to "check",
                        "captcha" to "",
                        "ul" to encryptedUser,
                        "pl" to encryptedPassword,
                        "random" to Math.random().toString(),
                    )
                ).use { parseJson(it.body?.string().orEmpty(), "$CAS_ORIGIN/cas/secondAuth") }
                val result = text(second, "result")
                if (result != "true") {
                    val message = text(second, "error").ifEmpty { "用户名或密码错误" }
                    throw JiaowuAuthenticationException(message)
                }
                val info = text(second, "info")
                if (info != "noAuth") {
                    throw JiaowuAuthenticationException("该账号需要二次认证（短信/微信验证），暂不支持自动登录")
                }

                // 4. 提交登录表单（跟随 302 跳转回教务系统，服务端下发 dd.CookieId 等 Cookie）
                val actionUrl = resolveCasUrl(action)
                postForm(
                    actionUrl,
                    linkedMapOf(
                        "rsa" to "",
                        "ul" to encryptedUser,
                        "pl" to encryptedPassword,
                        "lt" to lt,
                        "execution" to execution,
                        "choosenumber" to "",
                        "device" to deviceId,
                        "_eventId" to "submit",
                    )
                ).use { /* 跟随重定向，Cookie 由 CookieJar 保存 */ }

                if (hasSession()) {
                    // 用一次真实接口调用确认登录态可用
                    listBatches()
                    return
                }
                lastMessage = "统一身份认证未完成（第 $attempt 次尝试）"
            } catch (e: JiaowuAuthenticationException) {
                throw e
            } catch (e: JiaowuValidationException) {
                throw e
            } catch (e: JiaowuNetworkException) {
                throw e
            } catch (e: JiaowuResponseException) {
                lastMessage = e.message
            } catch (e: JiaowuApiException) {
                // 偶尔登录态尚未完全生效就调用了接口，重新走一遍登录流程
                lastMessage = e.message
            }
        }
        throw JiaowuAuthenticationException(lastMessage ?: "登录失败，请稍后重试")
    }

    /** 当前教务系统（ss.bnu.edu.cn）的 Cookie 字符串，可用于持久化登录态。 */
    fun cookieHeader(): String = jar.header("ss.bnu.edu.cn")

    fun close() {
        client.connectionPool.evictAll()
    }

    // ------------------------------------------------------------------
    // 批次
    // ------------------------------------------------------------------

    /** 获取学生选课批次列表（`xsxk_pclb`）。 */
    fun listBatches(): List<JiaowuBatch> {
        val payload = apiPost(BATCHES_PATH)
        val data = payload.optJSONArray("data") ?: JSONArray()
        val batches = mutableListOf<JiaowuBatch>()
        for (i in 0 until data.length()) {
            val row = data.optJSONObject(i) ?: continue
            batches.add(JiaowuBatch.fromApi(row))
        }
        return batches
    }

    /** 当前正在进行的批次；都不在进行中时返回开始时间最晚的批次（对应 SDK current_batch）。 */
    fun currentBatch(now: LocalDateTime = LocalDateTime.now()): JiaowuBatch {
        val batches = listBatches()
        if (batches.isEmpty()) throw JiaowuBatchException("当前账号没有可选课批次")
        return pickCurrentBatch(batches, now)
    }

    // ------------------------------------------------------------------
    // 学生专业信息与已选课程
    // ------------------------------------------------------------------

    /** 获取学生专业信息（`hqxszy`），其中 [JiaowuStudentProfile.majorId] 用于 kcapmx。 */
    fun getStudentProfile(xn: String, xqm: String): JiaowuStudentProfile {
        if (xn.isBlank() || xqm.isBlank()) throw JiaowuValidationException("xn 和 xqm 不能为空")
        val payload = apiPost(STUDENT_PROFILE_PATH, mapOf("xn" to xn, "xqm" to xqm))
        val data = payload.optJSONObject("data") ?: throw JiaowuResponseException("hqxszy 接口未返回学生专业信息")
        val profile = JiaowuStudentProfile.fromApi(data)
        if (profile.majorId.isEmpty()) throw JiaowuResponseException("hqxszy 接口返回的数据缺少 njzyid")
        return profile
    }

    /** 查询指定批次已选课程（`xk_yxkclist`）。 */
    fun listSelectedCourses(batch: JiaowuBatch): List<JiaowuSelectedCourse> {
        val payload = apiPost(
            SELECTED_COURSES_PATH,
            mapOf("pcid" to batch.pcid, "xn" to batch.xn, "xqm" to batch.xqm),
        )
        val data = payload.optJSONArray("data") ?: JSONArray()
        val courses = mutableListOf<JiaowuSelectedCourse>()
        for (i in 0 until data.length()) {
            val row = data.optJSONObject(i) ?: continue
            courses.add(JiaowuSelectedCourse.fromApi(row))
        }
        return courses
    }

    // ------------------------------------------------------------------
    // 课程安排明细（kcapmx）
    // ------------------------------------------------------------------

    /**
     * 获取某专业在某学期的全部课程安排明细（`kcapmx`）。
     * 不传 [njzyid] 时自动调用 `hqxszy` 获取当前学生的专业 id。
     */
    fun listCourseArrangements(
        batch: JiaowuBatch? = null,
        njzyid: String? = null,
        params: Map<String, String> = emptyMap(),
    ): JiaowuArrangementResult {
        val resolved = batch ?: currentBatch()
        val majorId = njzyid?.trim().orEmpty().ifEmpty {
            getStudentProfile(resolved.xn, resolved.xqm).majorId
        }
        val form = linkedMapOf<String, String>()
        form.putAll(params)
        form["njzyid"] = majorId
        form["xn"] = resolved.xn
        form["xqm"] = resolved.xqm
        val payload = apiPost(COURSE_ARRANGEMENTS_PATH, form)
        val data = payload.optJSONObject("data") ?: JSONObject()
        val rowsJson = data.optJSONArray("jslist") ?: JSONArray()
        val rows = (0 until rowsJson.length()).mapNotNull { rowsJson.optJSONObject(it) }
        val courses = buildCourseArrangements(rows)
        val total = JiaowuParsing.asInt(data.opt("zts")) ?: rows.size
        return JiaowuArrangementResult(courses = courses, total = total, semester = text(data, "xnxq"))
    }

    // ------------------------------------------------------------------
    // 底层请求
    // ------------------------------------------------------------------

    private fun apiPost(path: String, data: Map<String, String> = emptyMap()): JSONObject {
        val form = FormBody.Builder().apply { data.forEach { (k, v) -> add(k, v) } }.build()
        val url = origin + path
        val request = Request.Builder().url(url)
            .header("Accept", "*/*")
            .header("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8")
            .header("Origin", origin)
            .header("Referer", "$origin/www/dd/vue/spa/pkk")
            .header("User-Agent", USER_AGENT)
            .header("X-Requested-With", "XMLHttpRequest")
            .post(form)
            .build()
        val response = execute(request)
        return response.use { resp ->
            val status = resp.code
            val body = resp.body?.string().orEmpty()
            if (status == 401 || status == 403) {
                throw JiaowuAuthenticationException("登录状态可能已失效或没有访问权限（HTTP $status）", body)
            }
            if (status >= 400) throw JiaowuHttpException("请求失败（HTTP $status）", status)
            val payload = parseJson(body, url)
            validatePayload(payload, body)
            payload
        }
    }

    private fun postForm(url: String, form: Map<String, String>): Response {
        val body = FormBody.Builder().apply { form.forEach { (k, v) -> add(k, v) } }.build()
        val request = Request.Builder().url(url)
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            .header("Accept-Language", "zh-CN,zh;q=0.9")
            .header("Origin", CAS_ORIGIN)
            .header("Referer", "$CAS_ORIGIN/cas/login")
            .header("User-Agent", USER_AGENT)
            .post(body)
            .build()
        return execute(request)
    }

    private fun execute(request: Request): Response {
        try {
            return client.newCall(request).execute()
        } catch (e: IOException) {
            throw JiaowuNetworkException("网络请求失败：${e.message ?: e.javaClass.simpleName}", e)
        }
    }

    private fun parseJson(body: String, url: String): JSONObject {
        try {
            return JSONObject(body)
        } catch (e: Exception) {
            val lower = body.lowercase()
            if (lower.contains("<html") || lower.contains("<!doctype html") || body.contains("登录")) {
                throw JiaowuAuthenticationException("服务器返回了登录页面，登录状态可能已失效", body)
            }
            throw JiaowuResponseException("服务器返回的内容不是 JSON（$url）")
        }
    }

    private fun validatePayload(payload: JSONObject, body: String) {
        val success = payload.opt("success")
        val error = payload.opt("error")
        val code = payload.opt("code")
        var failed = false
        if (success != null && success != JSONObject.NULL && !isTruthy(success)) failed = true
        if (error != null && error != JSONObject.NULL && !isFalsy(error)) failed = true
        if (code != null && code != JSONObject.NULL && code.toString() != "200") failed = true
        if (!failed) return

        val message = text(payload, "message").ifEmpty { "接口返回失败" }
        val url = text(payload, "url")
        val authProblem = message.contains("登录") || message.contains("认证") ||
            message.contains("未授权") || message.contains("权限") ||
            url.contains("cas-bnu") || url.contains("login")
        if (authProblem) throw JiaowuAuthenticationException(message.ifEmpty { "登录状态已失效，请重新登录" }, body)
        val detail = message.ifEmpty {
            "success=${payload.opt("success")}, error=${payload.opt("error")}, code=${payload.opt("code")}, target=${text(payload, "target")}"
        }
        throw JiaowuApiException("接口调用失败：$detail", JiaowuParsing.asInt(code))
    }

    private fun isTruthy(value: Any): Boolean = when (value) {
        is Boolean -> value
        is Number -> value.toInt() == 1
        is String -> value.trim() == "1" || value.trim().equals("true", ignoreCase = true)
        else -> false
    }

    private fun isFalsy(value: Any): Boolean = when (value) {
        is Boolean -> !value
        is Number -> value.toInt() == 0
        is String -> value.trim() == "0" || value.trim().equals("false", ignoreCase = true)
        else -> false
    }

    // 注意：匿名访问入口时服务端也会下发 dd.SessionId / dd.PublicKey，只有登录成功后才会下发 dd.CookieId
    private fun hasSession(): Boolean = jar.has("ss.bnu.edu.cn", "dd.CookieId")

    private fun resolveCasUrl(action: String): String {
        if (action.startsWith("http://") || action.startsWith("https://")) return action
        val base = "$CAS_ORIGIN/".toHttpUrlOrNull() ?: return "$CAS_ORIGIN$action"
        return base.resolve(action)?.toString() ?: "$CAS_ORIGIN$action"
    }

    private fun rsaEncrypt(publicKeyBase64: String, value: String): String {
        try {
            val keyBytes = MiniBase64.decode(publicKeyBase64)
            val publicKey = KeyFactory.getInstance("RSA").generatePublic(X509EncodedKeySpec(keyBytes))
            val cipher = Cipher.getInstance("RSA/ECB/PKCS1Padding")
            cipher.init(Cipher.ENCRYPT_MODE, publicKey)
            return MiniBase64.encode(cipher.doFinal(value.toByteArray(Charsets.UTF_8)))
        } catch (e: Exception) {
            throw JiaowuResponseException("RSA 加密失败：${e.message}")
        }
    }

    // ------------------------------------------------------------------
    // kcapmx 聚合（与 Python 版 _build_course_arrangements 保持一致）
    // ------------------------------------------------------------------

    private fun buildCourseArrangements(rows: List<JSONObject>): List<JiaowuArrangementCourse> {
        val courseGroups = LinkedHashMap<String, MutableList<JSONObject>>()
        rows.forEachIndexed { index, row ->
            var key = text(row, "kcdm")
            if (key.isEmpty()) key = text(row, "kcmc").ifEmpty { "__course_$index" }
            courseGroups.getOrPut(key) { mutableListOf() }.add(row)
        }
        val result = mutableListOf<JiaowuArrangementCourse>()
        for ((_, courseRows) in courseGroups) {
            val first = courseRows.first()
            val code = text(first, "kcdm")
            val displayName = text(first, "kcmc")
            var name = displayName
            if (code.isNotEmpty() && name.endsWith("[$code]")) {
                name = name.removeSuffix("[$code]").trimEnd()
            }
            if (name.isEmpty()) name = displayName.ifEmpty { code }

            val classGroups = LinkedHashMap<String, MutableList<JSONObject>>()
            courseRows.forEachIndexed { index, row ->
                var key = text(row, "skbjdm")
                if (key.isEmpty()) key = text(row, "uuid").ifEmpty { "__class_$index" }
                classGroups.getOrPut(key) { mutableListOf() }.add(row)
            }

            val classes = mutableListOf<JiaowuArrangementClass>()
            for ((_, classRows) in classGroups) {
                val classFirst = classRows.first()
                val teachers = classRows.map { text(it, "jsxm") }.filter { it.isNotEmpty() }.distinct()
                val schedules = mutableListOf<JiaowuArrangementSchedule>()
                val seen = mutableSetOf<String>()
                for (row in classRows) {
                    val weekSpec = text(row, "zc")
                    val periodSpec = text(row, "jcxl")
                    val weekday = JiaowuParsing.asInt(row.opt("zj")) ?: 0
                    val weeks = WeekSpec.parse(weekSpec)
                    val periods = JiaowuParsing.parsePeriodSpec(periodSpec)
                    val location = JiaowuParsing.cleanLocation(text(row, "cdmc").ifEmpty { text(row, "skdd") })
                    val teacher = text(row, "jsxm")
                    val key = listOf(weekSpec, weekday.toString(), periodSpec, weeks.toString(), periods.toString(), location, teacher).joinToString("|")
                    if (!seen.add(key)) continue
                    schedules.add(JiaowuArrangementSchedule(weekSpec, weeks, weekday, periodSpec, periods, location, teacher))
                }
                schedules.sortWith(
                    compareBy(
                        { if (it.weekday > 0) it.weekday else 99 },
                        { it.periods.firstOrNull() ?: 99 },
                        { it.weeks.firstOrNull() ?: 999 },
                        { it.teacher },
                    )
                )
                classes.add(
                    JiaowuArrangementClass(
                        classCode = text(classFirst, "skbjdm"),
                        classNumber = text(classFirst, "skbh"),
                        courseCode = code,
                        courseName = name,
                        teachers = teachers,
                        mode = text(classFirst, "skfs"),
                        capacity = JiaowuParsing.asInt(classFirst.opt("xkrssx")),
                        planned = JiaowuParsing.asInt(classFirst.opt("pkrs")),
                        selected = JiaowuParsing.asInt(classFirst.opt("xks")),
                        remaining = JiaowuParsing.asInt(classFirst.opt("syrs")),
                        schedules = schedules,
                    )
                )
            }
            classes.sortWith(
                compareBy(
                    { JiaowuParsing.asInt(it.classNumber) ?: 9999 },
                    { it.classCode },
                )
            )
            result.add(
                JiaowuArrangementCourse(
                    code = code,
                    name = name,
                    displayName = displayName,
                    credits = JiaowuParsing.asDouble(first.opt("xf")),
                    hours = JiaowuParsing.asDouble(first.opt("zxs")),
                    categoryName = text(first, "kclbmc"),
                    department = text(first, "kkdw"),
                    classes = classes,
                )
            )
        }
        return result
    }

    // ------------------------------------------------------------------
    // CookieJar
    // ------------------------------------------------------------------

    private class Jar(initialCookie: String?) : CookieJar {
        private val hosts = mutableMapOf<String, MutableMap<String, Cookie>>()

        init {
            if (!initialCookie.isNullOrBlank()) {
                var cleaned = initialCookie.trim()
                if (cleaned.startsWith("Cookie:", ignoreCase = true)) cleaned = cleaned.substring(7).trim()
                for (part in cleaned.split(';')) {
                    val index = part.indexOf('=')
                    if (index <= 0) continue
                    val name = part.substring(0, index).trim()
                    val value = part.substring(index + 1).trim()
                    if (name.isEmpty()) continue
                    try {
                        val cookie = Cookie.Builder().domain("ss.bnu.edu.cn").path("/").name(name).value(value).build()
                        hosts.getOrPut("ss.bnu.edu.cn") { mutableMapOf() }[name] = cookie
                    } catch (_: Exception) {
                        // 忽略格式不正确的 Cookie
                    }
                }
            }
        }

        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            synchronized(hosts) {
                val map = hosts.getOrPut(url.host) { mutableMapOf() }
                cookies.forEach { map[it.name] = it }
            }
        }

        override fun loadForRequest(url: HttpUrl): List<Cookie> = synchronized(hosts) {
            hosts[url.host]?.values?.filter { it.matches(url) } ?: emptyList()
        }

        fun clear() = synchronized(hosts) { hosts.clear() }

        fun has(host: String, name: String): Boolean = synchronized(hosts) { hosts[host]?.containsKey(name) == true }

        fun header(host: String): String = synchronized(hosts) {
            hosts[host]?.values?.joinToString("; ") { "${it.name}=${it.value}" }.orEmpty()
        }
    }

    companion object {
        const val DEFAULT_HOST = "ss.bnu.edu.cn"
        const val SS_ORIGIN = "https://ss.bnu.edu.cn"
        const val CAS_ORIGIN = "https://cas.bnu.edu.cn"

        const val BATCHES_PATH = "/www/zy/xsxk/xsxk_pclb"
        const val STUDENT_PROFILE_PATH = "/www/zy/xsxk/hqxszy"
        const val SELECTED_COURSES_PATH = "/www/zy/xsxk/xk_yxkclist"
        const val COURSE_ARRANGEMENTS_PATH = "/www/zy/kbbp/kcapmx"

        const val USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/159.0.0.0 Safari/537.36"

        private const val MAX_LOGIN_ATTEMPTS = 4

        private val FORM_ACTION = Regex("<form[^>]*id=\"loginForm\"[^>]*action=\"([^\"]+)\"")
        private val LT_INPUT = Regex("name=\"lt\"[^>]*value=\"([^\"]+)\"")
        private val EXECUTION_INPUT = Regex("name=\"execution\"[^>]*value=\"([^\"]+)\"")

        /** 从批次列表中选出当前批次（对应 SDK current_batch 的选择规则）。 */
        fun pickCurrentBatch(batches: List<JiaowuBatch>, now: LocalDateTime = LocalDateTime.now()): JiaowuBatch {
            if (batches.isEmpty()) throw JiaowuBatchException("当前账号没有可选课批次")
            val active = batches.filter { it.isActive(now) }
            val candidates = if (active.isNotEmpty()) active else batches
            return candidates.maxWithOrNull(
                compareBy<JiaowuBatch>(
                    { it.startAt ?: LocalDateTime.MIN },
                    { it.sequence },
                    { it.xn },
                    { it.xqm },
                    { it.pcid },
                )
            ) ?: batches.first()
        }

        private fun normalizeOrigin(host: String): String {
            val text = host.trim().trimEnd('/')
            if (text.isEmpty()) return SS_ORIGIN
            return if (text.startsWith("http://") || text.startsWith("https://")) text else "https://$text"
        }
    }
}
