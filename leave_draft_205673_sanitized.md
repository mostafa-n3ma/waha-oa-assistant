# Leave Draft 205673 Sanitized

This was a successful UI-driven leave draft creation test. No raw session cookies are stored here.

## Input

```txt
flow=Leave Application(Local)
FLOW_ID=114
is_others_leave=1
pdf=Mostafa Nema Rasheed (05.07.2026-09.07.2026) Annual_Leave.pdf
```

## Created Draft

```txt
RUN_ID=205673
FLOW_ID=114
PRCS_ID=1
FLOW_PRCS=1
PRCS_KEY_ID=27290879
RUN_NAME=Leave Application(Local)(2026/07/10 15:59:40)
```

## URLs

```txt
Service Hall:
/general/approve_center/new/index_handle_affairs.php

Create draft:
POST /general/approve_center/new/edit.php?from=affairs&FLOW_ID=114&AUTO_NEW=2

Wrapper:
/general/approve_center/list/input_form/?MENU_FLAG=&RUN_ID=205673&FLOW_ID=114&PRCS_ID=1&FLOW_PRCS=1&AUTO_NEW=2&PRCS_KEY_ID=&AUTOMATIC_FLAG=1&from=affairs&AUTO_NEW=1&from=affairs

Editable form:
/general/approve_center/list/input_form/work_handle.php?actionType=handle&menu_flag=&run_id=205673&prcs_key_id=27290879&flow_id=114&prcs_id=1&flow_prcs=1&AUTO_NEW=1&getdata_search=&=&contact_id=0&general_director_assistant_is_read=&op_id=&op_time=1783688382.1207

Save endpoint:
POST /general/approve_center/list/input_form/input_submit.php
```

## Attachment

```txt
ATTACHMENT_ID_OLD=635855@2607_1879391839,
ATTACHMENT_NAME_OLD=Mostafa Nema Rasheed (05.07.2026-09.07.2026) Annual_Leave.pdf*
```

## Leave Fields

```txt
DATA_37  = employee selector value, list_id=59
DATA_16  = whether replace / apply on behalf flag
DATA_2   = ID Card Number, from selected employee picker record
DATA_3   = Department display, from selected employee/dept
DATA_3_ID= Department id
DATA_15  = Application Date, the draft-open/create date
DATA_7   = Leave Type dropdown
DATA_5   = Date Starting
DATA_6   = Ending Date
DATA_4   = Duration of Leave, auto-calculated from start/end
DATA_8   = Remaining Balance of Annual Leave, auto-filled by annual-leave DB check
```

## Notes

```txt
Date format: yyyy/MM/dd
Leave type options:
Sickness Leave, Personal Leave, Annual Leave, Marriage Leave, Bereavement Leave, Haj Leave, Maternity Leave, Other Leave

Filled-data save was tested successfully.
```

## Saved Values

Verified after reloading the saved form from the server:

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

## Save Notes

```txt
DATA_4 duration was calculated by OA from 2026/07/05 through 2026/07/09.
Duration calculation is local JS, not a separate API call.
DATA_8 annual leave balance was auto-filled by OA as 4.
Annual leave balance helper:
  POST /general/get_local_staff_remaining_annual_leave_day.ajax.php
  employees_name_id=608
  run_id=205673
Inferred pre-application remaining annual leave=9 days.
DATA_2 stayed blank in this UI test; future API automation should fill it from the employee cache if required.
Mostafa Nema Rasheed employee cache:
  DATA_37=608
  id_number=199412987780
```
