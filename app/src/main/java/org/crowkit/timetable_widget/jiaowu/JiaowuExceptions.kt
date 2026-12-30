package org.crowkit.timetable_widget.jiaowu

/** 教务 SDK 异常体系（对应 Python 版 jiaowu_sdk.exceptions）。 */
open class JiaowuException(message: String, cause: Throwable? = null) : Exception(message, cause)

/** 参数不合法。 */
class JiaowuValidationException(message: String) : JiaowuException(message)

/** 登录失败、Cookie 失效、返回登录页或无权限。 */
class JiaowuAuthenticationException(message: String, val body: String = "") : JiaowuException(message)

/** 批次不存在或无法解析。 */
class JiaowuBatchException(message: String) : JiaowuException(message)

/** 网络错误、HTTP 4xx/5xx。 */
class JiaowuHttpException(message: String, val statusCode: Int = 0) : JiaowuException(message)

/** 返回内容不是预期 JSON。 */
class JiaowuResponseException(message: String) : JiaowuException(message)

/** 接口返回 success != 1 或 error/code 异常。 */
class JiaowuApiException(message: String, val code: Int? = null) : JiaowuException(message)

/** 网络连接失败。 */
class JiaowuNetworkException(message: String, cause: Throwable? = null) : JiaowuException(message, cause)
