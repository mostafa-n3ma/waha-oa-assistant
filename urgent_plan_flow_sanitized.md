# Urgent Planned Work Flow Sanitized

Real API create test completed successfully. No raw session cookies are stored here.

## Service Hall Item

```txt
Display name: Urgent(Planned) Work Confirmation Form
FLOW_ID=165
Service Hall onclick:
quick_flow('165', 'New Work - Urgent(Planned) Work Confirmation Form', '', '1')
```

Because the fourth argument is `plugin=1`, the Service Hall loads plugin fields first:

```txt
POST /general/approve_center/new/get_new_work_plugin.php
FLOW_ID=165
```

Then `new_work_ok` submits the plugin form to:

```txt
POST /general/approve_center/new/edit.php?from=affairs&FLOW_ID=165&AUTO_NEW=2
Content-Type: multipart/form-data
Target iframe: submit_iframe
```

Expected success shape should match the other plugin flows:

```txt
submit_result.status == 1
submit_result.goto_url
```

Then open:

```txt
<goto_url>&AUTO_NEW=1&from=affairs
```

## Plugin Modal

Modal title:

```txt
Local Flow Urgent Work Confirmation
```

Visible text:

```txt
*Choose File:
Annex:
Template File: Urgent (Planned) Work Confirmation Form.xlsx
```

Main upload:

```txt
ATTACHMENT_maindoc_0=<required PDF>
```

Observed HTML/JS:

```txt
upload_limit=1
allow_type=pdf,
limit_total=1
ShowAddFileOnload('_maindoc', 1, '', jQuery('#maindoc_upload'))
```

Annex upload:

```txt
ATTACHMENT_annexdoc_0=<annex file>
```

Observed HTML/JS:

```txt
ShowAddFileOnload('_annexdoc', 1, 'no_limit', jQuery('#annex_upload'), 'no_limit')
```

Validation only requires the main document:

```txt
validArray[0] = {
  id: "MAINDOC_ATTACHMENT_ID_OLD",
  param: {suffix: "_maindoc"},
  type: HTML_CONTROL_TYPE.TD_CTRL_ADD_FILE,
  label: "Cashcall",
  isNull: true
}
```

The annex appears optional/no-limit from the inspected modal. User workflow expectation is to upload two attachments: one main PDF and one annex.

Template file:

```txt
/general/approve_center/plugin/turn/work_hr_local_flow_urgent_work_confirmation/Urgent_Planned_Work_Confirmation_Form.xlsx
```

Plugin callback id:

```txt
createBeforeCustomScript value:
work_hr_local_flow_urgent_work_confirmation_before_callBack_,
```

Note: the hidden input has `id="createBeforeCustomScript"` and no `name`; the Service Hall JavaScript reads it by id before submitting.

## API Test 205702

Test input:

```txt
Main confirmation PDF:
/Users/mostafanema/Downloads/Hassan Hasson Urgent Confirmation 21.6.pdf

Annex work order PDF:
/Users/mostafanema/Downloads/Hassan Hasson workOrder 21.6.pdf
```

Create call:

```txt
POST /general/approve_center/new/edit.php?from=affairs&FLOW_ID=165&AUTO_NEW=2
Content-Type: multipart/form-data

createBeforeCustomScript=work_hr_local_flow_urgent_work_confirmation_before_callBack_,
ATTACHMENT_maindoc_0=<Hassan Hasson Urgent Confirmation 21.6.pdf>
ATTACHMENT_annexdoc_0=<Hassan Hasson workOrder 21.6.pdf>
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

Editable iframe:

```txt
GET /general/approve_center/list/input_form/work_handle.php?actionType=handle&menu_flag=&run_id=205702&prcs_key_id=27291144&flow_id=165&prcs_id=1&flow_prcs=1&AUTO_NEW=1&getdata_search=&=&contact_id=0&general_director_assistant_is_read=&op_id=&op_time=1783750447.3773
```

Confirmed form shape:

```txt
No normal DATA_* inputs were present.
g_r_item="[A@],"
```

The main confirmation PDF is stored as the special main document / `ter` custom area, not the public annex:

```txt
AID=635886
MODULE=approve_center
YM=2607
ATTACHMENT_ID=1671842187
ATTACHMENT_NAME=Hassan Hasson Urgent Confirmation 21.6.pdf
Viewer endpoint pattern:
/module/OC/approve_center_pdf.php?MARK=ter&AID=<aid>&MODULE=approve_center&YM=<ym>&ATTACHMENT_ID=<id>&ATTACHMENT_NAME=<encoded_name>&OP_CODE=<redacted>
```

The work order PDF is stored in the normal public annex list:

```txt
ATTACHMENT_ID_OLD=635887@2607_1841402468,
ATTACHMENT_NAME_OLD=Hassan Hasson workOrder 21.6.pdf*
AID=635887
MODULE=approve_center
YM=2607
ATTACHMENT_ID=-909967102
size=467.8K
```

Important result:

```txt
The create step alone created the urgent draft and saved both files.
No input_submit.php save was required for this two-attachment urgent draft test.
The draft was not submitted/turned to the next workflow step.
```

## Current Confidence

Known:

```txt
FLOW_ID=165
Create endpoint
Required main PDF field name
Annex field name
Template URL
Validation behavior
Real API create with two files works
Main file lands in ter main-document area
Annex lands in public attachment list
```

Still not tested:

```txt
Final submit / turn-to-next-step.
```
