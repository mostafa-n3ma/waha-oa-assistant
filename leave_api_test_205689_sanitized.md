# Leave API Test 205689 Sanitized

This was a successful API-only leave draft creation and save test. No raw session cookies are stored here.

## Input

```txt
flow=Leave Application(Local)
FLOW_ID=114
is_others_leave=1
local_pdf=/Users/mostafanema/Downloads/Dhia'a Bader Abid Ali (12.07.2026-16.07.2026) Annual_Leave.pdf
uploaded_pdf_name=Dhia Bader Abid Ali Annual Leave 2026-07-12 to 2026-07-16.pdf
```

OA rejects upload filenames containing illegal characters such as:

```txt
/ \ ' " : * ? < > |
```

The local file can keep its original name, but the multipart upload should pass a safe `filename=...`.

## Created Draft

```txt
RUN_ID=205689
FLOW_ID=114
PRCS_ID=1
FLOW_PRCS=1
PRCS_KEY_ID=27290957
RUN_NAME=Leave Application(Local)(2026/07/10 23:11:32)
```

Create draft endpoint:

```txt
POST /general/approve_center/new/edit.php?from=affairs&FLOW_ID=114&AUTO_NEW=2

is_others_leave=1
createBeforeCustomScript=work_hr_local_flow_leave_before_callBack_,
ATTACHMENT_maindoc_0=<pdf file>
```

The create call returned:

```txt
status=1
goto_url=/general/approve_center/list/input_form/?MENU_FLAG=&RUN_ID=205689&FLOW_ID=114&PRCS_ID=1&FLOW_PRCS=1&AUTO_NEW=2&PRCS_KEY_ID=&AUTOMATIC_FLAG=1&from=affairs
```

Because the original filename contained an apostrophe, the initial create did not leave an attachment in `ATTACHMENT_ID_OLD`.
The working API path was to include the PDF in the draft-save multipart as `ATTACHMENT_0` with a safe filename.

## Employee

From `employees_cache.json`:

```txt
DATA_37=562
DATA_37_name=Dhia'a Bader Abid Ali
DATA_2=197577062208
DATA_3=SE Dept.
DATA_3_ID=18
position=Junior Coordinator
```

## Annual Leave Helper

Endpoint:

```txt
POST /general/get_local_staff_remaining_annual_leave_day.ajax.php
```

Payload:

```txt
employees_name_id=562
run_id=205689
```

Response:

```json
{"remaining_annual_leave":28,"this_year_annual_leave":28}
```

For leave from `2026/07/12` through `2026/07/16`:

```txt
DATA_4=5
DATA_8=23
```

`DATA_8` is `remaining_annual_leave - DATA_4`.

## Save Endpoint

```txt
POST /general/approve_center/list/input_form/input_submit.php
Content-Type: multipart/form-data
```

Important fields used:

```txt
AUTO_NEW=1
SAVE_FLAG=1
FLOW_TYPE=1
RUN_ID=205689
RUN_NAME=Leave Application(Local)(2026/07/10 23:11:32)
FLOW_ID=114
PRCS_ID=1
FLOW_PRCS=1
PRCS_KEY_ID=27290957
onekey_next_flag=0
action_flag=
op_id=1779412
op_time=1783714626.467

DATA_37=562
DATA_16=
DATA_2=197577062208
DATA_3=SE Dept.
DATA_3_ID=18
DATA_15=2026/07/10
DATA_7=Annual Leave
DATA_5=2026/07/12
DATA_6=2026/07/16
DATA_4=5
DATA_8=23

FLOW_AUTO_NUM=0
ATTACHMENT_0=<pdf file; safe filename>
ATTACH_PRIV=1
ATTACHMENT_ID_OLD=
ATTACHMENT_NAME_OLD=
TD_HTML_EDITOR_CONTENT=
```

All leave signature fields were included blank:

```txt
DATA_9, DATA_38, DATA_10, DATA_11, DATA_12
WEBSIGN_DATE_DATA_*
WEBSIGN_ENGLISH_NAME_DATA_*
WEBSIGN_BE_DEPUTE_DATA_*=0
WEBSIGN_BE_DEPUTE_USER_DATA_*
```

Save response callback:

```txt
status=update
msg=Save success
runId=205689
prcsKeyId=27290957
```

## Verified After Reload

Saved values verified by reloading `work_handle.php` from OA:

```txt
DATA_37=562
DATA_37_name=Dhia'a Bader Abid Ali
DATA_2=197577062208
DATA_3=SE Dept.
DATA_3_ID=18
DATA_15=2026/07/10
DATA_7=Annual Leave
DATA_5=2026/07/12
DATA_6=2026/07/16
DATA_4=5
DATA_8=23
```

Saved attachment:

```txt
ATTACHMENT_ID_OLD=635865@2607_830336335,
ATTACHMENT_NAME_OLD=Dhia Bader Abid Ali Annual Leave 2026-07-12 to 2026-07-16.pdf*
AID=635865
MODULE=approve_center
YM=2607
ATTACHMENT_ID=-494412266
size=82.5K
```

The draft was saved only. It was not submitted/turned to the next workflow step.
