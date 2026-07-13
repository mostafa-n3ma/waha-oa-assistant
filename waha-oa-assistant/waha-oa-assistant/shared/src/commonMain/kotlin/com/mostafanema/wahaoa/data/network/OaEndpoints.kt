package com.mostafanema.wahaoa.data.network

internal object OaEndpoints {
    const val BASE_URL = "https://oa.petroalwaha.com"
    const val CAPTCHA = "$BASE_URL/inc/authimg_waha.php"
    const val LOGIN = "$BASE_URL/logincheck.php"
    const val AUTHENTICATED_HOME = "$BASE_URL/general/index.php?isIE=0&modify_pwd=0"
}
