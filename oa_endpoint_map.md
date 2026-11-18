# Al-Waha OA Endpoint Map

Working notes for automating the OA website. The system is PHP session-cookie based.

## Login Flow

Keep one HTTP session / cookie jar for all steps.

1. `GET https://oa.petroalwaha.com/inc/authimg_waha.php`
   - Returns CAPTCHA PNG.
   - Creates initial PHP session cookies.

2. `POST https://oa.petroalwaha.com/logincheck.php`
   - `Content-Type: application/x-www-form-urlencoded`
   - Body:
     - `UNAME=<username>`
     - `PASSWORD=<base64 password>`
     - `VERIFICATION=<captcha text>`
     - `LANGUAGE=en`
     - `encode_type=1`
     - `oa_admin=`

3. Successful response redirects to:
   - `GET https://oa.petroalwaha.com/general/index.php?isIE=0&modify_pwd=0`

## Main OA Desktop

Main authenticated page:

```txt
GET /general/index.php?isIE=0&modify_pwd=0
```

Important menu tab paths found in the main page:

```txt
Service Hall        -> /general/approve_center/new
My Work             -> /general/approve_center/list
Work Query          -> /general/approve_center/dept_work_query/
Archive Work Query  -> /general/approve_center/archive_query/
```

## My Work / Application Lists

Wrapper page:

```txt
GET /general/approve_center/list/
```

The wrapper loads these iframe pages:

```txt
GET /general/approve_center/list/todo.php?leader_flow_id=&leader_prcs_flag=&sort_name=&sort_id=&is_overdue=0
GET /general/approve_center/list/tracking.php?&sort_id=
GET /general/approve_center/list/settles.php?leader_prcs_flag=&sort_id=&is_overdue=0&leader_flow_id=&sort_name=
```

Actual jqGrid data endpoint:

```txt
GET /general/approve_center/list/data/getdata.php
```

Observed query params:

```txt
action=list_mywork
pageType=todo
searchType=normal
search_para=
page=1
rows=10
sidx=prcs_time
sord=desc
```

Known `pageType` values from UI:

```txt
todo     -> To Do
tracking -> Tracking page iframe
settles  -> Have Done
```

Search modes supported by the UI:

```txt
searchType=normal
search_para=<free text>

searchType=adv
```

Advanced search fields are built in `puck.workflow.list.todo.js`.

For `todo`:

```txt
flow_id
run_name
leader_flow_id
leader_prcs_flag
flow_set
toread
search_begin_user
is_overdue
op_id
op_time
```

For `settles` / done:

```txt
flow_id
run_name
flow_set
toread
search_begin_user
flow_status
begin_time
end_time
my_operation
op_id
op_time
```

Useful filters:

```txt
flow_id=127  -> Overtime Application
flow_id=114  -> Leave Application
flow_id=165  -> Urgent(Planned) Work Confirmation Form
run_name=... -> Search by visible work/application title
flow_set=... -> UI category/group filter, likely HR / IT / FOSD etc.
```

The UI category autocomplete stores the category value in the option attribute
`flow_set`, then sends that value as `flow_set=<value>` in advanced search.
The HR Approval value is captured below. IT / FOSD still need one live capture
from the list filter UI or the corresponding header/options API.

Captured HR Approval tab:

```txt
sort_name=HR Approval
sort_id=5
leader_flow_id / flow_set =
26,27,29,30,40,41,60,91,113,114,115,126,127,128,129,130,131,132,136,133,137,165,169,175,
```

The HR Approval wrapper page is:

```txt
GET /general/approve_center/list/index.php?leader_flow_id=26,27,29,30,40,41,60,91,113,114,115,126,127,128,129,130,131,132,136,133,137,165,169,175,&sort_name=HR+Approval&sort_id=5
```

Status tab wrapper URLs for HR Approval:

```txt
To Do:
GET /general/approve_center/list/todo.php?leader_prcs_flag=&sort_id=5&is_overdue=0&leader_flow_id=26,27,29,30,40,41,60,91,113,114,115,126,127,128,129,130,131,132,136,133,137,165,169,175,&sort_name=HR+Approval

Tracking:
GET /general/approve_center/list/tracking.php?&sort_id=5

Have Done:
GET /general/approve_center/list/settles.php?leader_prcs_flag=&sort_id=5&is_overdue=0&leader_flow_id=26,27,29,30,40,41,60,91,113,114,115,126,127,128,129,130,131,132,136,133,137,165,169,175,&sort_name=HR+Approval
```

Important Tracking difference:

```txt
Tracking uses /general/approve_center/list/data/tracking/get_tracking_data.php
instead of /general/approve_center/list/data/getdata.php.
```

The Tracking page opened from the HR tab only sends `sort_id=5` and clears
`flow_set` on load. For automation, pass the HR flow list directly as `flow_id`
if HR-only tracking records are needed.

```txt
GET/POST /general/approve_center/list/data/tracking/get_tracking_data.php?flow_id=26,27,29,30,40,41,60,91,113,114,115,126,127,128,129,130,131,132,136,133,137,165,169,175,&flow_status=1&run_name=

Body:
_search=false&nd=<timestamp>&rows=10&page=1&sidx=&sord=desc
```

Observed Tracking defaults:

```txt
flow_id=all
flow_status=1   -> Doing
run_name=
```

Combined list strategy:

There does not appear to be one OA backend endpoint that returns To Do,
Tracking, and Have Done together. The app/tool should call each status endpoint
then merge client-side into one array with a local `bucket` / `status_list`
field.

```txt
todo      -> /general/approve_center/list/data/getdata.php?action=list_mywork&pageType=todo...
tracking  -> /general/approve_center/list/data/tracking/get_tracking_data.php...
have_done -> /general/approve_center/list/data/getdata.php?action=list_mywork&pageType=settles...
```

Normalize each row to at least:

```txt
bucket: todo | tracking | have_done
run_id / id
flow_id
work_name
flow_status
sponsor
sponsor_dept
current_user
current_step
operation/view metadata
raw: <original row>
```

Live UI-backed merge test on HR Approval tab:

```txt
todo      -> Total: 0 Rows, Page:1/1
tracking  -> Total: 2 Rows, Page:1/1
have_done -> Total: 528 Rows, Page:1/53
```

Warning: the visible Tracking tab opened from the HR Approval wrapper only used
`tracking.php?sort_id=5` and showed non-HR rows too. For HR-only tracking in the
automation layer, use the tracking data endpoint directly with the HR flow list
as `flow_id=<HR_FLOW_LIST>`.

Example: done list filtered to overtime only:

```txt
POST /general/approve_center/list/data/getdata.php?action=list_mywork&pageType=settles&searchType=adv&flow_id=127&run_name=&flow_set=&toread=&search_begin_user=&flow_status=&begin_time=&end_time=&my_operation=&op_id=&op_time=

Body:
_search=false&nd=<timestamp>&rows=10&page=1&sidx=prcs_time&sord=desc
```

Example: todo list filtered to a UI category after `flow_set` is known:

```txt
POST /general/approve_center/list/data/getdata.php?action=list_mywork&pageType=todo&searchType=adv&flow_id=&run_name=&leader_flow_id=&leader_prcs_flag=&flow_set=<captured_flow_set>&toread=&search_begin_user=&is_overdue=&op_id=&op_time=

Body:
_search=false&nd=<timestamp>&rows=10&page=1&sidx=prcs_time&sord=desc
```

Note: current todo list displayed `0` records during inspection, so a real row sample is still needed.

Observed `Have Done` list rendered 562 records. The rendered jqGrid columns include:

```txt
RUN_ID
ID
FLOW_ID
delegate type
primary key / PRCS_KEY_ID
actual step count
work name
flow status
sponsor
sponsor department
work step
completed time
current user
current step
my operation
operation/view link
```

Example rendered row:

```txt
RUN_ID: 204874
FLOW_ID: 127
PRCS_KEY_ID: 27283812
PRCS_ID: 1
FLOW_PRCS: 1
Work Name: Overtime Application(2026/07/03 10:41:01)
Flow Status: Finished
Sponsor: Mostafa Nema Rasheed
Sponsor Dept: SE Dept.
Completed Time: 2026/07/03 10:43
Operation: Agree / View
```

`View` links call:

```js
view_work('', RUN_ID, PRCS_KEY_ID, FLOW_ID, PRCS_ID, FLOW_PRCS)
```

Which opens:

```txt
GET /general/approve_center/list/print/?RUN_ID=<RUN_ID>&MENU_FLAG=&PRCS_KEY_ID=<PRCS_KEY_ID>&FLOW_ID=<FLOW_ID>&PRCS_ID=<PRCS_ID>&FLOW_PRCS=<FLOW_PRCS>
```

That wrapper loads the real read-only form iframe:

```txt
GET /general/approve_center/list/print.php?RUN_ID=<RUN_ID>&FLOW_ID=<FLOW_ID>&FLOW_VIEW=1,2,4,3,9,10&READ_CONTENT=&PRCS_ID=<PRCS_ID>&FLOW_PRCS=<FLOW_PRCS>&PRCS_KEY_ID=<PRCS_KEY_ID>&archive_time=&CHILD_RUN=0&is_doc_attachment=0&op_id=<op_id>&op_time=<op_time>
```

List row vs detail row:

The list/grid item only contains workflow metadata. It does not contain the
actual form fields such as selected employee, overtime/leave dates, hours, or
leave balance. Use `print.php` / the read-only form to get those details.

Example list metadata shape:

```json
{
  "bucket": "have_done",
  "run_id": "205623",
  "prcs_key_id": "27290436",
  "flow_id": "127",
  "prcs_id": "1",
  "flow_prcs": "1",
  "work_name": "Overtime Application(2026/07/09 20:21:21)",
  "flow_status": "Finished",
  "sponsor": "Mostafa Nema Rasheed",
  "sponsor_dept": "SE Dept.",
  "work_step": "Step1: Prepared by",
  "completed_time": "2026/07/09 20:24",
  "my_operation": "Agree",
  "view_url": "/general/approve_center/list/print/?RUN_ID=205623&MENU_FLAG=&PRCS_KEY_ID=27290436&FLOW_ID=127&PRCS_ID=1&FLOW_PRCS=1"
}
```

Example overtime details available from `print.php`:

```json
{
  "DATA_37": "employee internal id",
  "DATA_16": "application department",
  "DATA_17": "position",
  "DATA_18": "application date",
  "DATA_26": "current-month overtime hours",
  "DATA_28": "90-day overtime hours",
  "DATA_30": "year overtime hours",
  "DATA_13": "YYYY/MM/DD`HH:mm`HH:mm`hours`description",
  "overtime_rows": [
    {
      "date": "2026/07/11",
      "from": "08:00",
      "to": "16:00",
      "hours": "8",
      "description": "CRT Activities"
    }
  ],
  "attachments": "filename / uploader / uploaded_at",
  "flow_chart": "step history / approvers / begin-end times"
}
```

Enriched list strategy:

To build an application list with full details, do a two-stage fetch:

1. Fetch list rows from `todo`, `tracking`, and/or `settles`.
2. For each row, use its `RUN_ID`, `FLOW_ID`, `PRCS_KEY_ID`, `PRCS_ID`, and
   `FLOW_PRCS` to open the read-only form, then parse the form-specific details.

This can be done in a loop or in parallel with a small concurrency limit, for
example 5-10 detail requests at a time. Do not fire hundreds of `print.php`
requests at once; the OA site is old and slow.

Pseudo-shape:

```js
const listRows = await fetchHrRows({ bucket: "have_done", page: 1, rows: 100 });

const enriched = await mapLimit(listRows, 5, async (row) => {
  const detail = await fetchPrintDetails({
    run_id: row.run_id,
    flow_id: row.flow_id,
    prcs_key_id: row.prcs_key_id,
    prcs_id: row.prcs_id,
    flow_prcs: row.flow_prcs
  });

  return {
    ...row,
    details: detail
  };
});
```

Normalized final item shape:

```json
{
  "bucket": "have_done",
  "run_id": "205623",
  "flow_id": "127",
  "flow_type": "overtime",
  "work_name": "Overtime Application(2026/07/09 20:21:21)",
  "flow_status": "Finished",
  "sponsor": "Mostafa Nema Rasheed",
  "completed_time": "2026/07/09 20:24",
  "details": {
    "employee_name": "Mohammed Aaed Abdul-Mohsin",
    "employee_id": "1077",
    "application_dept": "SE Dept.",
    "position": "Junior Professional Engineer",
    "application_date": "2026/07/09",
    "overtime_rows": [
      {
        "date": "2026/07/11",
        "from": "08:00",
        "to": "16:00",
        "hours": "8",
        "description": "CRT Activities"
      }
    ],
    "attachments": [],
    "flow_chart": []
  }
}
```

Flow-specific parsers are needed:

```txt
flow_id=127 -> parse overtime form
flow_id=114 -> parse annual leave form
flow_id=165 -> parse urgent planned work attachments / flow only
```

### Signature Visibility / WebSign

Finished read-only forms contain signature data, but modern Chromium/Edge does
not render the visual seal by default.

Observed on overtime `RUN_ID=205623`, `FLOW_ID=127`:

```txt
SIGN_POS_DATA_20 -> Prepared by
SIGN_POS_DATA_41 -> User Dept. Section Head / NOT INVOLVED
SIGN_POS_DATA_21 -> Approved by User Dept.
SIGN_POS_DATA_22 -> Reviewed by HR Dept.
SIGN_POS_DATA_23 -> Approved by HR Dept.
SIGN_POS_DATA_24 -> Responsible Leader
```

Each signature position has DOM metadata:

```txt
sign_date
sign_english_name
sign_be_depute
sign_be_depute_user
sign_id
```

The real signature payload is stored in hidden fields:

```txt
DATA_20, DATA_21, DATA_22, DATA_23
```

Do not save the raw values in repo notes; they are long encoded signature
payloads.

Payload inspection result:

```txt
Decoded hidden DATA_20/DATA_21/DATA_22/DATA_23 values contain WebSign metadata
strings such as SIGN_POS_DATA_xx, DATA_xx, and seal.
No direct PNG/JPEG/GIF/BMP magic bytes were found.
```

So the hidden values are proprietary WebSign blobs, not images that can simply
be base64-decoded and displayed.

The page tries to render signatures through an old ActiveX/DLL object:

```html
<object id="DWebSignSeal"
        classid="CLSID:77709A87-71F9-41AE-904F-886976F99E3E"
        codebase="/module/websign/WebSign_trial.dll#version=4,5,1,2">
</object>
```

Observed in modern browser:

```txt
DWebSignSeal exists as an OBJECT tag
clientWidth/clientHeight = 0
methods available = []
```

So the DLL/ActiveX control is not loaded and `LoadSignData1()` cannot render the
signature images.

Static script:

```txt
/static/modules/approve_center/list/twebsignctrl.js
```

Important logic:

```js
if (is_ie) {
  LoadSignData1(sign_id);
} else {
  // loadWebSignData(sign_id, websign_id);
}
```

There is a commented non-IE fallback function:

```txt
POST /general/approve_center/list/input_form/websignData.php

FLOW_ID=<flow_id>
RUN_ID=<run_id>
ITEM_ID=<websign/item id>
PROTECT_VAL=<GetDataStrPrint(item)>
```

Expected response shape from the JS:

```json
[
  "base64_png_signature_image",
  "coordinate_element_id",
  "x,y,width,height"
]
```

This fallback is not automatically called by the shipped page. It still needs a
live authenticated POST test to confirm whether `ITEM_ID=DATA_20` or another
WebSign item id is accepted. If it works, the app can render old finished
signatures as normal images without IE. If not, signature visibility remains
IE/ActiveX-only.

Current in-app browser limitations during inspection:

```txt
document.cookie returned empty, likely because session cookies are HttpOnly.
Page-side script injection did not execute.
Auto-submit data-page POST to websignData.php was blocked by browser policy.
```

Windows Edge IE-mode "view source" capture for `RUN_ID=205623` confirmed:

```txt
The IE page source contains the same hidden signature payload fields.
The visual signatures are rendered client-side by DWebSignSeal ActiveX.
The source does not show an active websignData.php image-render request.
The page also includes a WebBrowser ActiveX object for IE print preview.
```

Relevant IE-only rendering behavior:

```txt
DWebSignSeal.SetStoreData(DATA_xx payload)
DWebSignSeal.FindSeal(...)
DWebSignSeal.MoveSealPosition(..., SIGN/PERSONAL target)
DWebSignSeal.ShowWebSeals()
DWebSignSeal.SetSealSignData(...)
```

Extra helper seen in the print page:

```txt
showSign(feed_id) opens:
GET /general/approve_center/list/sing_info.php?RUN_ID=<RUN_ID>&FEED_ID=<feed_id>
```

That helper appears related to handwritten/sign opinion details, not the main
seal rendering for `DATA_20` / `DATA_21` / `DATA_22` / `DATA_23`.

Next practical capture option:

```txt
Use Edge/DevTools on the real OA page and test/copy as cURL:
POST /general/approve_center/list/input_form/websignData.php
FLOW_ID=127
RUN_ID=205623
ITEM_ID=DATA_20
PROTECT_VAL=
```

If that returns JSON with base64 image data, the workaround is viable.

Live Mac Edge console test result:

```txt
POST /general/approve_center/list/input_form/websignData.php
DATA_20..DATA_24 -> HTTP 404
Response: No input file specified.
```

This means the guessed absolute path is wrong or the commented fallback script
was not deployed at that location. Next step is to inspect the loaded
`twebsignctrl.js` source in the logged-in browser and search for the exact
`loadWebSignData` URL.

Loaded `twebsignctrl.js` source from Mac Edge:

```txt
JS length: 9640
websign PHP urls found: input_form/websignData.php
```

The fallback function is real but disabled:

```txt
goLoadSignData()
  IE:     LoadSignData1(sign_id)
  non-IE: // loadWebSignData(sign_id, websign_id)
```

The WebSign id collection is also commented:

```txt
// var websign_id = '';
// websign_id += jQuery('input[name="SIGN_OBJECT"]').eq(count).attr('WEBSIGN_ID')+',';
```

So the non-IE image fallback looks unfinished in production: the only URL found
is relative, the call is commented out, and the page does not expose obvious
`WEBSIGN_ID` values in the observed signature inputs.

Final Mac Edge fallback path sweep:

```txt
input_form/websignData.php
/general/approve_center/list/input_form/websignData.php
/general/approve_center/list/print/input_form/websignData.php
/general/approve_center/list/websignData.php
```

Tested with:

```txt
ITEM_ID=DATA_20
ITEM_ID=DATA_20_seal
ITEM_ID=SIGN_POS_DATA_20
```

All combinations returned:

```txt
HTTP 404
Content-Type: text/html; charset=utf-8
Body: No input file specified.
```

Conclusion: `websignData.php` is not available in this production deployment.
The real visual signature rendering remains IE/ActiveX-only unless another
server-side renderer endpoint is discovered later.

Submit/turn attempt in Mac Edge on a prepared draft:

```txt
Clicking the Submit/Turn button did not reach a visible network submit.
The page showed a browser alert:
Please use Internet Explorer to handle!
```

Conclusion: non-IE submit is blocked client-side before the normal form POST is
made. Next useful step is to trace the alert stack/function name and inspect the
IE-only submit branch to see whether it only blocks the UI or whether it creates
required WebSign/certificate fields before posting.

Follow-up console scan on overtime draft:

```txt
RUN_ID=205709
PRCS_KEY_ID=27291295
FLOW_ID=127
```

Findings:

```txt
HTMLFormElement.submit blocker did not capture a form submit.
Alert tracer patched top page and frames, including hidden input_submit.php iframe,
but did not capture an alert stack.
Script scan did not find the exact alert text in loaded JS.
Candidate submit/form script found:
/general/approve_center/list/input_form/form.js?1783756026
```

Useful loaded documents/frames during scan:

```txt
top -> /general/approve_center/list/input_form/work_handle.php?...run_id=205709...
frame 1 -> /general/approve_center/list/input_form/input_submit.php
```

Next trace target: dump `CheckForm`, `save_form`, and related submit functions
from `form.js` / current page runtime.

Function dump result from the current console context:

```txt
Found:
form_validate()
quick_load()

Button scan only found:
INPUT value/text = turnCallback
A onclick = HideDialog('personal_sign')
```

This indicates the console context was likely the editable form iframe
`work_handle.php`, not the outer workflow toolbar page that owns the actual
Submit/Turn button. Next trace must start from `window.top` / parent frames, not
only the current frame's children.

Parent/frame scan later found:

```txt
turnCallback(ret)
```

Meaning:

```txt
input_submit.php calls turnCallback after a successful submit/save/turn result.
turnCallback handles statuses:
success, update, cancel, back, turned, validation
```

For `success`, it may call:

```txt
data/getIsAllowOnekeyNext.php
parent.turnSubmitOneKey(...)
parent.loadWorkHandleNext()
parent.workflowGoBackAction(ret.status)
```

This is the post-submit workflow handler, not the click handler that triggers
the IE-only alert. The remaining target is the toolbar/button onclick before
the submit.

Click logger finally identified the real Submit button:

```txt
Frame:
window.top > frame 7

URL:
/general/approve_center/list/input_form/?MENU_FLAG=&RUN_ID=205709&FLOW_ID=127&PRCS_ID=1&FLOW_PRCS=1&AUTO_NEW=2&PRCS_KEY_ID=&AUTOMATIC_FLAG=1&from=affairs&AUTO_NEW=1&from=affairs

Element:
INPUT#onekey_next.btn.btn-primary.btn-large
value/text: Submit
inline onclick: empty
```

Meaning the submit behavior is attached by script/jQuery, not inline HTML. Next
target is dumping the click handlers bound to `#onekey_next` in frame 7.

`#onekey_next` click handler captured:

```js
function(){
    if (!checkIsIE()){
        return;
    }

    jQuery.ajax({
        url: "/general/approve_center/list/data/record_op_time.php",
        type: "POST",
        data: {
            flow_id: flow_id,
            run_id: run_id,
            flow_prcs: flow_prcs,
            prcs_id: prcs_id,
            op_flag: 3
        },
        async: false,
        dataType: "json",
        success: function(data) {
            op_id = data.op_id;
            op_time = data.op_time;
            // possible back-step reason validation omitted here
            jQuery(window.frames["work_form_data"].window)[0].jQuery("#op_id").val(op_id);
            jQuery(window.frames["work_form_data"].window)[0].jQuery("#op_time").val(op_time);
            jQuery(window.frames["work_form_data"].window)[0].jQuery("#action_flag").val("NEXT_WORK");
            onekey_next();
        }
    });
}
```

Submit path now known:

```txt
Submit button
  -> checkIsIE()
  -> POST /general/approve_center/list/data/record_op_time.php
  -> set form iframe fields op_id, op_time, action_flag=NEXT_WORK
  -> onekey_next()
  -> likely input_submit.php / turnCallback path
```

Next trace targets:

```txt
checkIsIE()
onekey_next()
```

Need to inspect these before deciding whether non-IE submit can be safely
replicated. If `onekey_next()` depends on WebSign/ActiveX-generated fields,
submit still needs IE. If it only posts the already-saved form with
`action_flag=NEXT_WORK`, API-only submit may be possible for this step.

Captured `checkIsIE()`:

```js
function checkIsIE(){
    if(!(!!window.ActiveXObject || "ActiveXObject" in window)){
        alert("Please use Internet Explorer to handle!");
        return false;
    }
    return true;
}
```

Captured `onekey_next()`:

```txt
Sets #onekey_next_flag = 1 in work_form_data iframe.
Sets window.DCOUMENT_BUTTON_SPECIAL_TREATMENT_ONEKEY_NEXT = true.
If special treatment mode is active, opens a modal.
Otherwise calls turn_next().
```

Captured `turnSubmitOneKey(turn_data)`:

```txt
POST ../turn/turn_submit.php

Data includes:
RUN_ID
FLOW_ID
PRCS_ID
FLOW_PRCS
PRCS_KEY_ID
TOP_FLAG_OLD
TURNALL_FLAG
NEXT_PRCS_STR
TOP_DEFAULT_STR
NEXT_USER_STR
PRCS_BACK
TURN_PRIV
TURN_PRIV_FLAG
FLOW_TYPE
IS_DISPOSABLE
one_key_distribute_flag
ACTION_TYPE
OPERATION_FLAG=7
op_time
op_id
```

Important: `checkIsIE()` itself only checks for ActiveX support and raises the
IE alert. It does not create signature data. The next unknown is `turn_next()`,
which may still call the form submit path and/or WebSign code.

Captured `turn_next()`:

```js
function turn_next() {
    var child_window = jQuery(window.frames["work_form_data"].window)[0];
    if (child_window) {
        var signflag = child_window.next_finish_run();
        if(signflag == false) {
            return;
        }
    }
    lockButton();
    jQuery(window.frames["work_form_data"].document).find("#Symbol").val(run_name);
    jQuery(window.frames["work_form_data"].document).find("#run_name_old").val(jQuery("#run_name_old").val());
    if (child_window) {
        if(edit_run_name(jQuery("#run_id_old").val(), 2, 2) == false){
            jQuery(this).attr("disabled", false);
            child_window.jQuery("#onekey_next_flag").val(0);
            return;
        }
        if(child_window.sign_str) {
            if(child_window.autoAddSeal() === false) {
                unlockButton();
                return;
            }
        }
        child_window.CheckForm("t");
    }
}
```

Meaning:

```txt
turn_next()
  -> work_form_data.next_finish_run()
  -> lockButton()
  -> update #Symbol and #run_name_old in form iframe
  -> edit_run_name(...)
  -> if child_window.sign_str exists, child_window.autoAddSeal()
  -> child_window.CheckForm("t")
```

Remaining trace targets are inside the form iframe:

```txt
next_finish_run()
autoAddSeal()
CheckForm(flag)
```

This confirms submit may involve auto-sign/seal logic if `sign_str` is present.
Need these child-frame functions before deciding whether API-only submit is
legitimate for overtime/leave first-step drafts.

Child `work_form_data` iframe dump for overtime draft `RUN_ID=205709`:

```txt
child.sign_str = DATA_20,DATA_41,DATA_21,DATA_22,DATA_23,DATA_24,
```

`next_finish_run()` and `is_finish_feedback()` currently just return true.

`autoAddSeal()` behavior:

```txt
Runs only when:
(G_ACTION_TYPE == '0' || G_ACTION_TYPE == '1' || G_ACTION_TYPE == '2')
and there are .websign[auto_sign="1"] or .manywebsign[auto_sign="1"] elements.

Then:
POST /general/approve_center/list/data/update_op_time.php
GET  /module/sel_seal/get_user_first_seal_id.php
For each auto-sign field:
  DWebSignSeal.FindSeal(item_sign_id + "_seal", 2)
  addSeal(item_sign_id, seal_id)
POST /general/approve_center/list/data/update_op_time.php
```

If the ActiveX/WebSign call fails:

```txt
The signature operation failed, please contact your system administrator
```

If no seal is available:

```txt
Can't find signature, please contact your system administrator and make signature
```

`CheckForm(flag)` partial behavior:

```txt
POST /general/approve_center/list/data/update_op_time.php
validates pending attachments
requires SignLoadFlag == true
runs G_SAVE_FORM_CHECK_OPTION functions
runs form_validate()
sets work_level and Symbol
sets SAVE_FLAG = flag
calls LV_Submit()
POST /general/approve_center/list/data/update_op_time.php
continues into fieldManager/onSubmit handling for submit flags
```

Remaining unknowns:

```txt
Whether this draft has auto-sign fields active:
  .websign[auto_sign="1"], .manywebsign[auto_sign="1"]

Full tail of CheckForm(flag)
LV_Submit()
addSeal(...)
```

Captured `addSeal(item, seal_id)`:

```txt
Uses ActiveX/WebSign directly:
DWebSignSeal.SetCurrTime(...)
SetStore(item)
DWebSignSeal.SetPosition(..., "SIGN_POS_" + item)
DWebSignSeal.AddSeal("http://oa.petroalwaha.com/module/sel_seal/get.php?ID=<seal_id>", item + "_seal")
DWebSignSeal.SetSealSignData(item + "_seal", str)
DWebSignSeal.SetMenuItem(item + "_seal", 261)
DWebSignSeal.LockSealPosition(obj_name)
```

Also writes visible/sign metadata:

```txt
WEBSIGN_DATE_<item>
WEBSIGN_ENGLISH_NAME_<item>
WEBSIGN_BE_DEPUTE_<item>
WEBSIGN_BE_DEPUTE_USER_<item>
```

And logs seal usage:

```txt
POST /module/sel_seal/seal_log.php
TYPE=database
ID=<seal_id>
run_id=<g_run_id>
prcs_id=<g_prcs_id>
```

Conclusion: if `autoAddSeal()` is required for a submit step, that step cannot
be honestly reproduced on Mac/phone with API calls alone because the seal blob
is generated by the WebSign ActiveX control.

Decision check for overtime draft `RUN_ID=205709`:

```json
{
  "G_ACTION_TYPE": "0",
  "SignLoadFlag": true,
  "sign_str": "DATA_20,DATA_41,DATA_21,DATA_22,DATA_23,DATA_24,",
  "autoSignCount": 1,
  "websignCount": 6
}
```

Because `autoSignCount=1` and `G_ACTION_TYPE=0`, `autoAddSeal()` is active on
submit. For this first-step overtime submit, the official path needs WebSign
ActiveX to create/sign the Prepared by seal before `CheckForm("t")` posts the
form.

The print wrapper also has a `SaveFile` endpoint for exporting a full work zip:

```txt
GET /module/save_file/?ATTACHMENT_ID=approve_center,RUN_ID:<RUN_ID>&IS_VIEW=0&ATTACHMENT_NAME=<encoded work name>.zip
```

## Service Hall / New Application

Service Hall page:

```txt
GET /general/approve_center/new/index_handle_affairs.php
```

Flow IDs found:

```txt
Leave Application(Local) -> FLOW_ID=114
Overtime Application     -> FLOW_ID=127
```

Both are launched from:

```js
quick_flow(FLOW_ID, title, '', '1')
```

Because the fourth argument is `plugin=1`, the website first loads plugin fields:

```txt
POST /general/approve_center/new/get_new_work_plugin.php
Content-Type: application/x-www-form-urlencoded

FLOW_ID=114
```

or:

```txt
FLOW_ID=127
```

Then the modal form submits to:

```txt
POST /general/approve_center/new/edit.php?from=affairs&FLOW_ID=<FLOW_ID>&AUTO_NEW=2
Content-Type: multipart/form-data
Target iframe: submit_iframe
```

Expected successful iframe result contains:

```js
submit_result.status == '1'
submit_result.goto_url
```

The app then opens:

```txt
<goto_url>&AUTO_NEW=1&from=affairs
```

Observed created overtime draft after pressing `New Work`:

```txt
GET /general/approve_center/list/input_form/?MENU_FLAG=&RUN_ID=204879&FLOW_ID=127&PRCS_ID=1&FLOW_PRCS=1&AUTO_NEW=2&PRCS_KEY_ID=&AUTOMATIC_FLAG=1&from=affairs&AUTO_NEW=1&from=affairs
```

The top page is mostly workflow controls. It loads editable form data in iframe `work_form_data`:

```txt
GET /general/approve_center/list/input_form/work_handle.php?actionType=handle&menu_flag=&run_id=204879&prcs_key_id=27283863&flow_id=127&prcs_id=1&flow_prcs=1&AUTO_NEW=1&getdata_search=&=&contact_id=0&general_director_assistant_is_read=&op_id=&op_time=1783071491.0637
```

The editable iframe posts to:

```txt
POST /general/approve_center/list/input_form/input_submit.php
Content-Type: multipart/form-data
Target iframe: HiddenIframe
```

Core hidden submit fields observed:

```txt
SAVE_FLAG=1
FLOW_TYPE=1
RUN_ID=204879
RUN_NAME=Overtime Application(2026/07/03 12:38:09)
FLOW_ID=127
PRCS_ID=1
FLOW_PRCS=1
PRCS_KEY_ID=27283863
AUTO_NEW=1
onekey_next_flag=0
action_flag=
op_id=
op_time=
```

Save/submit behavior:

- `CheckForm(1)` means save.
- `CheckForm('t')` / turn action means submit/turn to next step.
- Before save/submit, JS calls:

```txt
POST /general/approve_center/list/data/update_op_time.php
```

With:

```txt
op_id=<current op_id>
op_time=<current op_time>
op_flag=<text marker>
```

Attachment upload endpoints in editable form:

```txt
POST /general/approve_center/list/input_form/upload_attach_batch.php?RUN_ID=<RUN_ID>&FLOW_ID=<FLOW_ID>&PRCS_ID=<PRCS_ID>&FLOW_PRCS=<FLOW_PRCS>
POST /general/approve_center/list/input_form/batch_upload_attach.php?RUN_ID=<RUN_ID>&FLOW_ID=<FLOW_ID>&PRCS_ID=<PRCS_ID>&FLOW_PRCS=<FLOW_PRCS>&FLOW_NAME=Overtime Application&ITEM_ID=
```

## Leave Application Pre-Step

Flow:

```txt
FLOW_ID=114
```

Plugin modal fields:

```txt
is_others_leave=0    # applying for self
is_others_leave=1    # applying on behalf of others
ATTACHMENT_maindoc_0=<pdf file>
createBeforeCustomScript=work_hr_local_flow_leave_before_callBack_,
```

Business meaning:

```txt
No  -> apply for self
Yes -> apply on behalf of others
```

Validation observed:

- Radio field is required.
- If `is_others_leave=1`, a PDF attachment is required.
- If `is_others_leave=0`, attachment may not be required by the pre-step validation.

Template file:

```txt
/general/approve_center/plugin/turn/work_hr_local_flow_leave/leave_application.doc
```

Confirmed after fresh login on 2026/07/10:

```txt
Service Hall item:
quick_flow('114', 'New Work - Leave Application(Local)', '', '1')

Modal title:
Leave Application

Modal form fields:
is_others_leave=1    # Yes, apply on behalf of others
is_others_leave=0    # No, apply for self
ATTACHMENT_maindoc_0=<pdf file>
createBeforeCustomScript=work_hr_local_flow_leave_before_callBack_,

Upload limit:
upload_limit=1
allow_type=pdf,
limit_total=1

Template link:
/general/approve_center/plugin/turn/work_hr_local_flow_leave/leave_application.doc
```

Important validation detail from modal JS:

```txt
is_others_leave is always required.
If is_others_leave=1, MAINDOC_ATTACHMENT_ID_OLD is required.
The modal label shows "*Choose File", but the JS validation only adds the file requirement for behalf-of-others.
```

## Leave Application Draft Creation Test

Observed after clicking `New Work` from the Leave Application modal:

```txt
Date tested: 2026/07/10
Flow: Leave Application(Local)
FLOW_ID=114
is_others_leave=1
PDF attached in browser:
Mostafa Nema Rasheed (05.07.2026-09.07.2026) Annual_Leave.pdf
```

Create call pattern is the same Service Hall plugin path used by overtime:

```txt
POST /general/approve_center/new/edit.php?from=affairs&FLOW_ID=114&AUTO_NEW=2
Content-Type: multipart/form-data

is_others_leave=1
createBeforeCustomScript=work_hr_local_flow_leave_before_callBack_,
ATTACHMENT_maindoc_0=<pdf file>
```

Create result opened:

```txt
GET /general/approve_center/list/input_form/?MENU_FLAG=&RUN_ID=205673&FLOW_ID=114&PRCS_ID=1&FLOW_PRCS=1&AUTO_NEW=2&PRCS_KEY_ID=&AUTOMATIC_FLAG=1&from=affairs&AUTO_NEW=1&from=affairs
```

Wrapper page loaded editable iframe:

```txt
GET /general/approve_center/list/input_form/work_handle.php?actionType=handle&menu_flag=&run_id=205673&prcs_key_id=27290879&flow_id=114&prcs_id=1&flow_prcs=1&AUTO_NEW=1&getdata_search=&=&contact_id=0&general_director_assistant_is_read=&op_id=&op_time=1783688382.1207
```

Created draft identifiers:

```txt
RUN_ID=205673
FLOW_ID=114
PRCS_ID=1
FLOW_PRCS=1
PRCS_KEY_ID=27290879
RUN_NAME=Leave Application(Local)(2026/07/10 15:59:40)
```

Attachment after create:

```txt
ATTACHMENT_ID_OLD=635855@2607_1879391839,
ATTACHMENT_NAME_OLD=Mostafa Nema Rasheed (05.07.2026-09.07.2026) Annual_Leave.pdf*
```

Editable form submit endpoint:

```txt
POST /general/approve_center/list/input_form/input_submit.php
Content-Type: multipart/form-data
```

Core submit fields observed on new leave draft:

```txt
AUTO_NEW=1
SAVE_FLAG=1
FLOW_TYPE=1
RUN_ID=205673
RUN_NAME=Leave Application(Local)(2026/07/10 15:59:40)
FLOW_ID=114
PRCS_ID=1
FLOW_PRCS=1
PRCS_KEY_ID=27290879
onekey_next_flag=0
action_flag=
op_id=
op_time=
```

Leave-specific editable fields:

```txt
DATA_37     = Employee picker hidden value, same picker as overtime.
              Selector icon calls DataSelect('59','DATA_37','1','','650')
DATA_37_name = Employee display name span, not submitted as DATA field.
DATA_16     = Whether replace / apply on behalf flag text field. Empty on new draft.
DATA_2      = ID Card Number, comes from the selected employee picker record.
DATA_3      = Department display text, comes from/defaults from selected employee dept.
DATA_3_ID   = Department id, default observed SE Dept. = 18
DATA_15     = Application Date, default date when the draft is opened/created, yyyy/MM/dd
DATA_7      = Leave Type select, required
DATA_5      = Date Starting, required, yyyy/MM/dd format
DATA_6      = Ending Date, required, yyyy/MM/dd format
DATA_4      = Duration of Leave, auto-calculated by page after start/end dates
DATA_8      = Remaining Balance of Annual Leave, auto-filled by annual leave DB check
```

Leave type options:

```txt
Sickness Leave
Personal Leave
Annual Leave
Marriage Leave
Bereavement Leave
Haj Leave
Maternity Leave
Other Leave
```

Manual UI note:

```txt
The Leave Type dropdown displays the same values in this order:
Sickness Leave
Personal Leave
Annual Leave
Marriage Leave
Bereavement Leave
Haj Leave
Maternity Leave
Other Leave
```

Signature fields are present but blank on draft save:

```txt
Prepared by: DATA_9 plus WEBSIGN_*_DATA_9
Checked by Section Head: DATA_38 plus WEBSIGN_*_DATA_38
Department Manager: DATA_10 plus WEBSIGN_*_DATA_10
Reviewed by HR Department: DATA_11 plus WEBSIGN_*_DATA_11
Approved by HR Department: DATA_12 plus WEBSIGN_*_DATA_12
```

Leave helper endpoints discovered from page JS:

```txt
POST /general/get_local_staff_remaining_annual_leave_day.ajax.php
Used when DATA_7 = Annual Leave after start/end date change.
Inputs from JS:
  employees_name_id = DATA_37
  run_id = RUN_ID

Response fields used by JS:
  remaining_annual_leave
  this_year_annual_leave

Client then calculates:
  DATA_8 = parseInt(remaining_annual_leave) - parseInt(DATA_4)

POST /general/get_local_staff_personal_leave_day.ajax.php
Used when DATA_7 = Personal Leave.
Inputs from JS:
  user_id = DATA_37
  run_id = RUN_ID
  duration_of_leave = DATA_4

Response check:
  if res.status == 1, page warns that personal leave exceeds 30 days/year.
```

Local JS calculates `DATA_4` duration inclusively:

```txt
day_work = (ending_date - starting_date) / one_day
if day_work < 0: day_work = 0
else: day_work++
```

Upload endpoints shown in the leave form:

```txt
POST /general/approve_center/list/input_form/upload_attach_batch.php?RUN_ID=205673&FLOW_ID=114&PRCS_ID=1&FLOW_PRCS=1
POST /general/approve_center/list/input_form/batch_upload_attach.php?RUN_ID=205673&FLOW_ID=114&PRCS_ID=1&FLOW_PRCS=1&FLOW_NAME=Leave Application(Local)&ITEM_ID=
```

## Leave Application Filled Draft Save Test

Successful filled-data save for the same draft:

```txt
Date tested: 2026/07/10
RUN_ID=205673
FLOW_ID=114
PRCS_ID=1
FLOW_PRCS=1
PRCS_KEY_ID=27290879
RUN_NAME=Leave Application(Local)(2026/07/10 15:59:40)
```

Saved values verified after reloading the form from the server:

```txt
DATA_37=608
DATA_37_name=Mostafa Nema Rasheed
DATA_2=
DATA_3=SE Dept.
DATA_3_ID=18
DATA_15=2026/07/10
DATA_7=Annual Leave
DATA_5=2026/07/05
DATA_6=2026/07/09
DATA_4=5
DATA_8=4
ATTACHMENT_ID_OLD=635855@2607_1879391839,
ATTACHMENT_NAME_OLD=Mostafa Nema Rasheed (05.07.2026-09.07.2026) Annual_Leave.pdf*
```

Important observations:

```txt
The duration was calculated by OA after both dates were set:
  2026/07/05 through 2026/07/09 => DATA_4=5
  This is local browser JS, not a separate server/API call.

The annual leave balance helper returned/produced:
  DATA_8=4
  Helper call pattern:
    POST /general/get_local_staff_remaining_annual_leave_day.ajax.php
    employees_name_id=608
    run_id=205673
  Since DATA_4=5 and DATA_8=4, inferred pre-application remaining annual leave was 9 days.

In this test, DATA_2 remained blank after selecting Mostafa from the employee picker.
For future API automation, populate DATA_2 from employees_cache.json if OA does not fill it.
For Mostafa Nema Rasheed, local cache has:
  DATA_37=608
  id_number=199412987780
```

## Leave Application API-Only Save Test

Successful API-only create and draft save:

```txt
Date tested: 2026/07/10
RUN_ID=205689
FLOW_ID=114
PRCS_ID=1
FLOW_PRCS=1
PRCS_KEY_ID=27290957
RUN_NAME=Leave Application(Local)(2026/07/10 23:11:32)
```

Input:

```txt
Employee: Dhia'a Bader Abid Ali
DATA_37=562
DATA_2=197577062208
DATA_3=SE Dept.
DATA_3_ID=18
DATA_15=2026/07/10
DATA_7=Annual Leave
DATA_5=2026/07/12
DATA_6=2026/07/16
DATA_4=5
```

Annual helper:

```txt
POST /general/get_local_staff_remaining_annual_leave_day.ajax.php

employees_name_id=562
run_id=205689

Response:
remaining_annual_leave=28
this_year_annual_leave=28

Saved DATA_8=23
```

Important attachment finding:

```txt
OA rejects upload filenames containing characters such as:
/ \ ' " : * ? < > |
```

The local PDF filename contained an apostrophe. The working API save uploaded the same local file with a sanitized multipart filename:

```txt
ATTACHMENT_0=@<local pdf>;filename=Dhia Bader Abid Ali Annual Leave 2026-07-12 to 2026-07-16.pdf
```

The save endpoint can upload the PDF during draft save:

```txt
POST /general/approve_center/list/input_form/input_submit.php
Content-Type: multipart/form-data

SAVE_FLAG=1
RUN_ID=205689
RUN_NAME=Leave Application(Local)(2026/07/10 23:11:32)
FLOW_ID=114
PRCS_ID=1
FLOW_PRCS=1
PRCS_KEY_ID=27290957
DATA_37=562
DATA_2=197577062208
DATA_3=SE Dept.
DATA_3_ID=18
DATA_15=2026/07/10
DATA_7=Annual Leave
DATA_5=2026/07/12
DATA_6=2026/07/16
DATA_4=5
DATA_8=23
ATTACHMENT_0=<pdf file with safe filename>
ATTACH_PRIV=1
ATTACHMENT_ID_OLD=
ATTACHMENT_NAME_OLD=
```

Save response:

```txt
msg=Save success
status=update
runId=205689
prcsKeyId=27290957
```

Verified after reloading the saved form:

```txt
DATA_37=562
DATA_37_name=Dhia'a Bader Abid Ali
DATA_2=197577062208
DATA_7=Annual Leave
DATA_5=2026/07/12
DATA_6=2026/07/16
DATA_4=5
DATA_8=23

ATTACHMENT_ID_OLD=635865@2607_830336335,
ATTACHMENT_NAME_OLD=Dhia Bader Abid Ali Annual Leave 2026-07-12 to 2026-07-16.pdf*
```

This was a draft save only, not final submit/turn-to-next-step.

Full sanitized notes:

```txt
leave_api_test_205689_sanitized.md
```

## Urgent Planned Work Confirmation Pre-Step

Real API create test completed successfully on 2026/07/11.

Flow:

```txt
Urgent(Planned) Work Confirmation Form -> FLOW_ID=165
```

Service Hall item:

```txt
quick_flow('165', 'New Work - Urgent(Planned) Work Confirmation Form', '', '1')
```

Because `plugin=1`, it uses the same plugin/new-work flow:

```txt
POST /general/approve_center/new/get_new_work_plugin.php

FLOW_ID=165
```

Then the plugin form submits to:

```txt
POST /general/approve_center/new/edit.php?from=affairs&FLOW_ID=165&AUTO_NEW=2
Content-Type: multipart/form-data
Target iframe: submit_iframe
```

Modal title:

```txt
Local Flow Urgent Work Confirmation
```

Plugin upload fields:

```txt
ATTACHMENT_maindoc_0=<required main PDF>
ATTACHMENT_annexdoc_0=<annex file>
```

Main document upload settings:

```txt
upload_limit=1
allow_type=pdf,
limit_total=1
ShowAddFileOnload('_maindoc', 1, '', jQuery('#maindoc_upload'))
```

Annex upload settings:

```txt
ShowAddFileOnload('_annexdoc', 1, 'no_limit', jQuery('#annex_upload'), 'no_limit')
```

Validation requires only the main document:

```txt
id=MAINDOC_ATTACHMENT_ID_OLD
suffix=_maindoc
type=HTML_CONTROL_TYPE.TD_CTRL_ADD_FILE
label=Cashcall
isNull=true
```

Template file:

```txt
/general/approve_center/plugin/turn/work_hr_local_flow_urgent_work_confirmation/Urgent_Planned_Work_Confirmation_Form.xlsx
```

Plugin callback id read by Service Hall JS:

```txt
work_hr_local_flow_urgent_work_confirmation_before_callBack_,
```

API test:

```txt
Main confirmation PDF:
Hassan Hasson Urgent Confirmation 21.6.pdf

Annex work order PDF:
Hassan Hasson workOrder 21.6.pdf

POST /general/approve_center/new/edit.php?from=affairs&FLOW_ID=165&AUTO_NEW=2
createBeforeCustomScript=work_hr_local_flow_urgent_work_confirmation_before_callBack_,
ATTACHMENT_maindoc_0=<main confirmation pdf>
ATTACHMENT_annexdoc_0=<work order annex pdf>
```

Create response:

```txt
status=1
goto_url=/general/approve_center/list/input_form/?MENU_FLAG=&RUN_ID=205702&FLOW_ID=165&PRCS_ID=1&FLOW_PRCS=1&AUTO_NEW=2&PRCS_KEY_ID=&AUTOMATIC_FLAG=1&from=affairs
```

Created draft:

```txt
RUN_ID=205702
FLOW_ID=165
PRCS_ID=1
FLOW_PRCS=1
PRCS_KEY_ID=27291144
RUN_NAME=Urgent(Planned) Work Confirmation Form(2026/07/11 09:13:39)
```

Verified form shape:

```txt
No normal DATA_* fields were present.
g_r_item="[A@],"
```

Main confirmation PDF landed in the special main-document `ter` iframe:

```txt
AID=635886
MODULE=approve_center
YM=2607
ATTACHMENT_ID=1671842187
ATTACHMENT_NAME=Hassan Hasson Urgent Confirmation 21.6.pdf
Viewer endpoint pattern:
/module/OC/approve_center_pdf.php?MARK=ter&AID=<aid>&MODULE=approve_center&YM=<ym>&ATTACHMENT_ID=<id>&ATTACHMENT_NAME=<encoded_name>&OP_CODE=<redacted>
```

Work order PDF landed in the normal Annex attachment list:

```txt
ATTACHMENT_ID_OLD=635887@2607_1841402468,
ATTACHMENT_NAME_OLD=Hassan Hasson workOrder 21.6.pdf*
AID=635887
MODULE=approve_center
YM=2607
ATTACHMENT_ID=-909967102
```

Important result:

```txt
Create step alone saved both files. No input_submit.php save was required.
The draft was not submitted/turned to the next workflow step.
```

Full sanitized notes:

```txt
urgent_plan_flow_sanitized.md
```

## Overtime Application Pre-Step

Flow:

```txt
FLOW_ID=127
```

Plugin modal fields:

```txt
is_others_overtime=0    # applying for self
is_others_overtime=1    # applying on behalf of others
ATTACHMENT_maindoc_0=<pdf file>
createBeforeCustomScript=work_hr_overtime_application_form_before_callBack_,
```

Business meaning:

```txt
No  -> apply for self
Yes -> apply on behalf of others
```

Validation observed:

- Radio field is required.
- PDF attachment is required for this pre-step in practice, even when `is_others_overtime=0`.

Template file:

```txt
/general/approve_center/plugin/turn/work_hr_overtime_application_form/Overtime_Application_Form.xlsx
```

## Overtime Read-Only Form Fields

Example inspected:

```txt
RUN_ID=204874
FLOW_ID=127
PRCS_KEY_ID=27283812
PRCS_ID=1
FLOW_PRCS=1
```

Read-only form endpoint:

```txt
GET /general/approve_center/list/print.php?RUN_ID=204874&FLOW_ID=127&FLOW_VIEW=1,2,4,3,9,10&READ_CONTENT=&PRCS_ID=1&FLOW_PRCS=1&PRCS_KEY_ID=27283812&archive_time=&CHILD_RUN=0&is_doc_attachment=0&op_id=1764872&op_time=1783070906.1599
```

Rendered form fields observed:

```txt
Employee's Name
Application Dept.
Position
Application Date
Overtime Hours for the Current Month
Overtime Hours Within 90 Days
Overtime Hours During the Year
Overtime report rows:
  Date
  From
  To
  Number of Hours
  Description / Justification
Total hours
Attachment list
Flow chart / approval steps
```

Hidden field mapping from inspected read-only overtime form:

```txt
DATA_37 = employee HR user ID
DATA_16 = application department
DATA_17 = position
DATA_18 = application date
DATA_26 = overtime hours current month
DATA_28 = overtime hours within 90 days
DATA_30 = overtime hours during year
DATA_13 = overtime rows joined with backticks:
          date`from`to`hours`description
```

Employee profile link pattern:

```txt
GET /general/alwaha_hr/personnel_file/profile_detail.php?hr_user_id=<DATA_37>
```

Attachment download pattern:

```txt
GET /inc/attach.php?AID=<aid>&MODULE=approve_center&YM=<ym>&ATTACHMENT_ID=<attachment_id>&ATTACHMENT_NAME=<encoded filename>
```

Digital signature / IE clue found in read-only form:

```html
<object id="DWebSignSeal" classid="CLSID:77709A87-71F9-41AE-904F-886976F99E3E" codebase="/module/websign/WebSign_trial.dll#version=4,5,1,2"></object>
```

This confirms the web signature control is an old IE/ActiveX-style object.

## Overtime Editable Form Fields

Editable form iframe:

```txt
/general/approve_center/list/input_form/work_handle.php
```

Form action:

```txt
POST /general/approve_center/list/input_form/input_submit.php
```

Important `DATA_*` fields observed in a newly created overtime draft:

```txt
DATA_37      = employee HR user ID / employee selector backing value
DATA_36      = whether applying on behalf of others
DATA_16      = application department display text
DATA_16_ID   = application department ID
DATA_17      = position
DATA_18      = application date
DATA_26      = overtime hours for current month
DATA_28      = overtime hours within 90 days
DATA_30      = overtime hours during year
DATA_13      = overtime report list control, serialized from visible rows
DATA_20      = Prepared by signature
DATA_41      = User Dept Section Head signature
DATA_21      = User Dept signature
DATA_22      = HR review signature
DATA_23      = HR approval signature
DATA_24      = Responsible Leader signature
```

Employee selector details:

```html
<span class="data_name" id="DATA_37_name" _data_list_id="59"></span>
<input type="hidden" name="DATA_37" value="">
<img class="data_select" onclick="DataSelect('59','DATA_37','1','','650')" name="DATA_37" title="Employee Name">
<img class="data_clear" onclick="DataClear('DATA_37')" name="DATA_37_clear" title="Clear">
```

Meaning:

```txt
DATA_37      = selected employee HR user ID
DATA_37_name = selected employee display name container
data list 59 = employee picker/list source
```

The employee picker is opened by:

```js
DataSelect('59','DATA_37','1','','650')
```

This opens a popup/list of employee names and IDs. Need to inspect this popup next to find the search endpoint and result payload.

Position:

```txt
DATA_17 = free text position field
```

Applying-on-behalf flag:

```txt
DATA_36 = whether replace/apply for other people
```

Observed value during created draft:

```txt
DATA_36=1
```

Administrative overtime fields:

```txt
DATA_26 = overtime hours for current month
DATA_28 = overtime hours within 90 days
DATA_30 = overtime hours during year
```

These are shown/filled by system logic from employee overtime history. User notes:

- `DATA_28 >= 40` within 90 days should block completion.
- `DATA_30 >= 120` during year should block completion.
- These fields become hidden after the page fully initializes; they are effectively admin/system fields.
- The page has buggy behavior around this visibility/initialization.

The overtime report table is a list-view control:

```txt
Control table id: LV_13
Serialized hidden input: TD_HTML_EDITOR_BPM_LIST_VIEW_DATA_13
Logical field: DATA_13
```

Columns:

```txt
Date
From
To
Number of Hours
Description / Justification
```

Field config says `DATA_13` list columns have this writable/readonly pattern:

```txt
Date: writable
From: writable
To: writable
Number of Hours: readonly/calculated
Description: writable
```

Captured filled draft after clicking the real form `Save` button in the in-app browser:

```txt
RUN_ID=205628
FLOW_ID=127
PRCS_ID=1
FLOW_PRCS=1
PRCS_KEY_ID=27290468
RUN_NAME=Overtime Application(2026/07/09 21:46:54)
Wrapper op_id=1778304
Wrapper op_time=1783628980.4901
```

Important: the page has two visible `Save` buttons:

```txt
Save file number modify -> input name=return, title="Save file number modify"
Real form save          -> input id=save, name=save, value=Save
```

The real form save uses:

```txt
POST /general/approve_center/list/input_form/input_submit.php
Content-Type: multipart/form-data
Target iframe: HiddenIframe
```

Captured key save fields:

```txt
target=parent
callback=turnCallback
Symbol=Overtime Application(2026/07/09 21:46:54)
run_name_old=Overtime Application(2026/07/09 21:46:54)
AUTO_NEW=0
SAVE_FLAG=1
FLOW_TYPE=1
RUN_ID=205628
RUN_NAME=Overtime Application(2026/07/09 21:46:54)
FLOW_ID=127
PRCS_ID=1
FLOW_PRCS=1
PRCS_KEY_ID=27290468
work_level=0
sign_object=0
onekey_next_flag=0
one_key_distribute_flag=0
action_flag=
op_id=1778308
op_time=1783629590.3558
```

Captured data fields from the filled draft:

```txt
DATA_37=544
DATA_37_name=Abbas Khudhur Mohsin
DATA_36=1
DATA_16=SE Dept.
DATA_16_ID=18
DATA_17=coordinator
DATA_18=2026/07/09
DATA_26=0.0
DATA_28=16
DATA_30=42
```

Captured overtime list row:

```txt
Date=2026/07/10
From=08:00
To=16:00
Number of Hours=8
Description=test(Deseription and Justification of Overtime Work)

DOM row serialization:
2026/07/10`08:00`16:00`8`test(Deseription and Justification of Overtime Work)
```

`LV_13` attributes from the filled draft:

```txt
name=DATA_13
lv_title=Date`From`To`Number of Hours`Deseription and Justification of Overtime Work`
lv_coltype=datetime`text`text`text`text`
readonly=0`0`0`1`0
lv_sum=0`0`0`1`0
formdata=120`80`80`120`480`
```

Date/time format confirmed from DOM widgets:

```txt
Application date DATA_18: yyyy/MM/dd
Overtime row date:       yyyy/MM/dd
Overtime From/To:        HH:mm
```

At page idle, the hidden input below was present but empty:

```txt
TD_HTML_EDITOR_BPM_LIST_VIEW_DATA_13=
```

Edge DevTools cURL confirmed that immediately before submit, the page fills this field:

```txt
TD_HTML_EDITOR_BPM_LIST_VIEW_DATA_13=
2026/07/10`08:00`16:00`8` test(Deseription and Justification of Overtime Work)`
```

Notes:

```txt
- The actual posted list field name is TD_HTML_EDITOR_BPM_LIST_VIEW_DATA_13.
- The posted value ended with a trailing backtick.
- This sample also had one leading space before the description value.
- Multiple-row serialization still needs a sample before assuming the row delimiter.
```

Web-signature fields are included even during save and are blank/zero before signing:

```txt
WEBSIGN_DATE_DATA_20=
WEBSIGN_ENGLISH_NAME_DATA_20=
WEBSIGN_BE_DEPUTE_DATA_20=0
WEBSIGN_BE_DEPUTE_USER_DATA_20=
DATA_20=

WEBSIGN_DATE_DATA_41=
WEBSIGN_ENGLISH_NAME_DATA_41=
WEBSIGN_BE_DEPUTE_DATA_41=0
WEBSIGN_BE_DEPUTE_USER_DATA_41=
DATA_41=

WEBSIGN_DATE_DATA_21=
WEBSIGN_ENGLISH_NAME_DATA_21=
WEBSIGN_BE_DEPUTE_DATA_21=0
WEBSIGN_BE_DEPUTE_USER_DATA_21=
DATA_21=

WEBSIGN_DATE_DATA_22=
WEBSIGN_ENGLISH_NAME_DATA_22=
WEBSIGN_BE_DEPUTE_DATA_22=0
WEBSIGN_BE_DEPUTE_USER_DATA_22=
DATA_22=

WEBSIGN_DATE_DATA_23=
WEBSIGN_ENGLISH_NAME_DATA_23=
WEBSIGN_BE_DEPUTE_DATA_23=0
WEBSIGN_BE_DEPUTE_USER_DATA_23=
DATA_23=

WEBSIGN_DATE_DATA_24=
WEBSIGN_ENGLISH_NAME_DATA_24=
WEBSIGN_BE_DEPUTE_DATA_24=0
WEBSIGN_BE_DEPUTE_USER_DATA_24=
DATA_24=
```

Attachment fields in the save payload:

```txt
FLOW_AUTO_NUM=0
ATTACHMENT_0=<empty file input>
ATTACH_PRIV=1
ATTACHMENT_ID_OLD=635799@2607_1503917238,
ATTACHMENT_NAME_OLD=Hussein Kamel OT 06-25-2026 .pdf*
TD_HTML_EDITOR_CONTENT=
```

Do not save raw copied cURL into the project because it contains session cookies.

## API-Only Overtime Draft Test

Successful end-to-end API-only draft creation and save:

```txt
Date tested: 2026/07/09
Flow: Overtime Application
FLOW_ID=127
PDF source file: /Users/mostafanema/Downloads/Sattar Jabbar Abid 11.07.2026OverTime.pdf
```

Employee resolved from local SE employee cache:

```txt
User input name: Sattar jabar
Resolved employee: Sattar Jabbar Abid
DATA_37=553
employee_code=AL0011
DATA_16=SE Dept.
DATA_16_ID=18
```

Draft create call:

```txt
POST /general/approve_center/new/edit.php?from=affairs&FLOW_ID=127&AUTO_NEW=2
Content-Type: multipart/form-data

is_others_overtime=1
createBeforeCustomScript=work_hr_overtime_application_form_before_callBack_,
ATTACHMENT_maindoc_0=<pdf file>
```

Create response:

```txt
status=1
goto_url=/general/approve_center/list/input_form/?MENU_FLAG=&RUN_ID=205631&FLOW_ID=127&PRCS_ID=1&FLOW_PRCS=1&AUTO_NEW=2&PRCS_KEY_ID=&AUTOMATIC_FLAG=1&from=affairs
```

Wrapper page provided:

```txt
RUN_ID=205631
FLOW_ID=127
PRCS_ID=1
FLOW_PRCS=1
PRCS_KEY_ID=27290485
RUN_NAME=Overtime Application(2026/07/09 23:53:12)
work_handle iframe:
/general/approve_center/list/input_form/work_handle.php?actionType=handle&menu_flag=&run_id=205631&prcs_key_id=27290485&flow_id=127&prcs_id=1&flow_prcs=1&AUTO_NEW=1&getdata_search=&=&contact_id=0&general_director_assistant_is_read=&op_id=&op_time=1783630418.2202
```

Attachment after create:

```txt
ATTACHMENT_ID_OLD=635815@2607_124805292,
ATTACHMENT_NAME_OLD=Sattar Jabbar Abid 11.07.2026OverTime.pdf*
```

Overtime counters helper:

```txt
POST /general/getOvertimeAccumulatedDuration.php

employees_name_id=553
flow_id=127
run_id=205631
```

Response:

```json
{
  "this_month_overtime_hour": "8.0",
  "this_90_day_overtime_hour": 24,
  "this_year_overtime_hour": 44.9,
  "responsible_dept_leader": "lidengjin"
}
```

Operation token call:

```txt
POST /general/approve_center/list/data/record_op_time.php

flow_id=127
run_id=205631
flow_prcs=1
prcs_id=1
op_flag=1
```

Response:

```json
{
  "op_id": "1778311",
  "op_time": 1783630542.9672
}
```

Save call:

```txt
POST /general/approve_center/list/input_form/input_submit.php
Content-Type: multipart/form-data
```

Important save data:

```txt
RUN_ID=205631
RUN_NAME=Overtime Application(2026/07/09 23:53:12)
FLOW_ID=127
PRCS_ID=1
FLOW_PRCS=1
PRCS_KEY_ID=27290485
AUTO_NEW=1
SAVE_FLAG=1
FLOW_TYPE=1
onekey_next_flag=0
op_id=1778311
op_time=1783630542.9672

DATA_37=553
DATA_36=1
DATA_16=SE Dept.
DATA_16_ID=18
DATA_17=coordinator
DATA_18=2026/07/09
DATA_26=8.0
DATA_28=24
DATA_30=44.9
TD_HTML_EDITOR_BPM_LIST_VIEW_DATA_13=2026/07/11`08:00`16:00`8` CRT Activities`
ATTACHMENT_ID_OLD=635815@2607_124805292,
ATTACHMENT_NAME_OLD=Sattar Jabbar Abid 11.07.2026OverTime.pdf*
```

Save response callback:

```json
{
  "status": "update",
  "onekey_next_flag": 0,
  "flowId": "127",
  "prcsId": "1",
  "flowPrcs": "1",
  "runId": "205631",
  "prcsKeyId": "27290485",
  "runName": "Overtime Application(2026/07/09 23:53:12)",
  "msg": "Save success",
  "work_level": "0",
  "signRefresh": true
}
```

Verification GET of `work_handle.php` after save confirmed:

```txt
DATA_37=553
DATA_37_name=Sattar Jabbar Abid
DATA_17=coordinator
DATA_18=2026/07/09
DATA_26=8.0
DATA_28=24
DATA_30=44.9
fields_event_config DATA_13 init_value=2026/07/11`08:00`16:00`8`CRT Activities
attachment visible=Sattar Jabbar Abid 11.07.2026OverTime.pdf
```

Observed overtime helper endpoint:

```txt
POST /general/getOvertimeAccumulatedDuration.php
```

Payload:

```txt
employees_name_id=<DATA_37>
flow_id=<FLOW_ID>
run_id=<RUN_ID>
```

Response is used by JS to fill:

```txt
DATA_26 = this_month_overtime_hour
DATA_28 = this_90_day_overtime_hour
DATA_30 = this_year_overtime_hour
```

The same JS also checks thresholds:

```txt
current month >= 10 hours
90 days >= 40 hours
year >= 120 hours
```

Created test draft during inspection:

```txt
RUN_ID=204879
FLOW_ID=127
PRCS_KEY_ID=27283863
PRCS_ID=1
FLOW_PRCS=1
```

## Still To Discover

- Real JSON row shape from `list/data/getdata.php` when records exist.
- Exact serialized `DATA_13` value format during save after rows are filled.
- Exact submit/turn-to-next-step payload after clicking Submit.
- Whether save alone succeeds without IE signature.
- Whether final submit is blocked by the ActiveX signature object.
- Attachment upload behavior if files are uploaded inside the later draft page.

## Continuation Notes

Current inspected draft:

```txt
RUN_ID=204879
FLOW_ID=127
PRCS_KEY_ID=27283863
PRCS_ID=1
FLOW_PRCS=1
```

Current browser ended at employee picker:

```txt
GET /module/data_selector/index.php?list_id=59&ctrl_id=DATA_37&allow_link=1&form_name=
```

The picker opened incorrectly in the in-app browser because it lost `window.opener`, but the user opened it successfully in Edge. Screenshot showed:

```txt
Total: 42 rows
Page: 1/5
10 rows/page
Columns:
  Employee's Name
  Name in Motherland
  Dept
  Op. / Select
```

Picker config discovered:

```txt
list_id=59
table_name=hr_user_info
record_key=id
record_name=user_name
visible fields include:
  user_name
  name_in_motherland
  dept_id
  position
filter:
  dept_id = LOGIN_DEPT_ID
  status = 1
```

Picker data endpoint confirmed from Edge DevTools:

```txt
POST /module/data_selector/data/getdata.php
```

Observed URL params:

```txt
list_id=59
_curr_flow_id=127
_curr_run_id=205628
user_name=<optional search>
```

Observed POST body:

```txt
_search=false
nd=<timestamp_ms>
page=1
rows=10
sidx=
sord=desc
```

Response pagination:

```txt
records=42
total=5
rows per page=10
page 5 row count=2
```

Response row fields include:

```txt
id                  -> HR user id / selector value used in DATA_37
uid
user_id
employee_code
c_id
user_name           -> English employee name / selector display text
name_in_motherland  -> Arabic employee name
dept_id             -> observed SE Dept. as 18
position
position_arabic
employee_type
status
id_number
security_no
birthday
starting_date
private_email
official_email
private_mobile
office_mobile
degree
major
school
living_area
martial_status
children
mother_name
bank_account
attach_id
attach_name
sort
```

Saved local employee data files:

```txt
employees_raw.json       -> combined full raw rows from all 5 pages
employees_cache.json     -> cleaned app-friendly records
employees_cache.csv      -> same cleaned records for spreadsheet viewing
employees_page_1.json    -> raw page response
employees_page_2.json
employees_page_3.json
employees_page_4.json
employees_page_5.json
```

Example row mapping:

```txt
DATA_37=544
DATA_37_name=Abbas Khudhur Mohsin
employee_code=AL0004
dept_id=18
position=Junior Coordinator
```

Important limitation:

```txt
list_id=59 filter_condition:
  ('dept_id' = '{LOGIN_DEPT_ID}' and 'status' = '1')
  or ('{LOGIN_USER_ID}' = 'husamali')
```

For the current login user `mostafa.n3ma`, the employee picker is restricted to the login department. All fetched HR picker records were `dept_id=18`.

## OA Main User Directory

The main OA desktop exposes a separate user directory tree. This is broader than the HR employee picker, but it is not the same data source:

```txt
GET /inc/user_list/tree.php
```

Root query observed from main page:

```txt
MANAGE_FLAG=0
DEPT_ID=0
PARA_URL2=/general/ipanel/user/user_info.php
PARA_TARGET=_blank
PARA_ID=WINDOW
PARA_VALUE=1
MODULE_ID=2
DEPT_PRIV=1
ROLE_PRIV=2
PRIV_NO_FLAG=0
OP_SMS=1
```

Root response returns department nodes with lazy JSON URLs:

```txt
dept_id
title
uid_count
json=/inc/user_list/tree.php?DEPT_ID=<dept_id>&...
```

Department node responses return OA users:

```txt
uid
user_id
title/display_name
dept_id
url=/general/ipanel/user/user_info.php?UID=<uid>&USER_ID=<user_id>&WINDOW=1&DEPT_ID=<dept_id>
online
```

Fetched results:

```txt
department_count=90
user_count=787
```

Saved separately from the HR picker cache:

```txt
company_user_directory_raw.json
company_user_directory_cache.json
company_user_directory_cache.csv
user_tree_dept0.html
user_tree_dept9_it.json
```

Important distinction:

```txt
HR picker list_id=59:
  DATA_37 = hr_user_info.id
  contains detailed HR employee fields
  restricted to login department for normal users

OA user directory:
  uid/user_id = OA account identifiers
  contains names and department membership across departments
  does not directly provide DATA_37
```

## Workday and Rest Day Swap Application (FLOW_ID 178)

Live read-only form and network inspection on 2026-10-10 is recorded in
[workday_rest_day_swap_flow_sanitized.md](workday_rest_day_swap_flow_sanitized.md).
It documents the employee and swap field IDs, five approval roles, embedded
workflow history, and `/general/get_swap_validation_data.php` validation contract
observed in the form JavaScript. Create/save/submit payload capture remains pending.


### Tracking current workflow fields (verified 2026-10-10)

`get_tracking_data.php` returns named row properties: `run_id`, `flow_id`, `run_name`, `flow_status`, `current_work_step`, `user_name`, `handling_time`, `status`, `opration`. This differs from Have Done's `cell` array. Clean HTML from step/status values; use `user_name` span `title` for complete handlers (visible text truncates). Tracking `id` is RUN_ID, not PRCS_KEY_ID. See the swap investigation for the verified example and implemented support.
