package com.mostafanema.wahaoa.data.network

internal object OaEndpoints {
    const val BASE_URL = "https://oa.petroalwaha.com"
    const val CAPTCHA = "$BASE_URL/inc/authimg_waha.php"
    const val LOGIN = "$BASE_URL/logincheck.php"
    const val AUTHENTICATED_HOME = "$BASE_URL/general/index.php?isIE=0&modify_pwd=0"
    const val APPLICATION_LIST = "$BASE_URL/general/approve_center/list/data/getdata.php"
    const val TRACKING_LIST =
        "$BASE_URL/general/approve_center/list/data/tracking/get_tracking_data.php"
    const val APPLICATION_DETAILS = "$BASE_URL/general/approve_center/list/print.php"
    const val DELETE_APPLICATION_DRAFT = "$BASE_URL/general/approve_center/list/delete.php"
    const val CREATE_ANNUAL_LEAVE_DRAFT =
        "$BASE_URL/general/approve_center/new/edit.php?from=affairs&FLOW_ID=114&AUTO_NEW=2"
    const val CREATE_URGENT_WORK_DRAFT =
        "$BASE_URL/general/approve_center/new/edit.php?from=affairs&FLOW_ID=165&AUTO_NEW=2"
    const val CREATE_OVERTIME_DRAFT =
        "$BASE_URL/general/approve_center/new/edit.php?from=affairs&FLOW_ID=127&AUTO_NEW=2"
    const val CREATE_SWAP_DRAFT =
        "$BASE_URL/general/approve_center/new/edit.php?from=affairs&FLOW_ID=178&AUTO_NEW=1"
    const val SWAP_VALIDATION = "$BASE_URL/general/get_swap_validation_data.php"
    const val ANNUAL_LEAVE_BALANCE =
        "$BASE_URL/general/get_local_staff_remaining_annual_leave_day.ajax.php"
    const val OVERTIME_COUNTERS = "$BASE_URL/general/getOvertimeAccumulatedDuration.php"
    const val SAVE_APPLICATION_DRAFT =
        "$BASE_URL/general/approve_center/list/input_form/input_submit.php"
    const val RECORD_OPERATION_TIME =
        "$BASE_URL/general/approve_center/list/data/record_op_time.php"
}
