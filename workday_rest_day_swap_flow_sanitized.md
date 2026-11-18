# Workday and Rest Day Swap Application — OA investigation

Inspected live in Edge on 2026-10-10 (Asia/Baghdad). Read-only investigation of existing application RUN_ID 216230; a second tracking entry, 216229, confirms the same FLOW_ID. No draft was created, saved, signed, submitted, or deleted. Credentials, cookies, signing authorization codes, signature blobs, and employee-specific narrative values are omitted.

## Identity and observed request sequence

- Application title: Workday and Rest Day Swap Application.
- FLOW_ID: `178`.
- Tracking screen shows current step `Step4: Reviewed by HR Department`, flow status `Doing`, handling status `Not Receive`.
- View link: `view_work('', '216230', '', '178', '', '')`.
- Flow link: `flow_view('216230', '178')`.

Observed read-only document requests:

```text
GET /general/approve_center/list/print/?RUN_ID=216230&MENU_FLAG=&PRCS_KEY_ID=&FLOW_ID=178
GET /general/approve_center/list/print.php?RUN_ID=216230&FLOW_ID=178&FLOW_VIEW=1,2,4,3,9,10&READ_CONTENT=&PRCS_ID=1&FLOW_PRCS=1&PRCS_KEY_ID=27494412&archive_time=&CHILD_RUN=0&is_doc_attachment=0&op_id=&op_time=
```

The wrapper resolves the missing process identifiers. The inner request returned HTTP 200 and HTML (~65 KB uncompressed). Session authentication is supplied by the existing browser session, not URL credentials.

The actual `print.php` HTML includes both form fields and a rendered **Flow Chart** table with step history, handlers, per-handler states, begin/end timestamps and delegation information. A separate flow-view request is not required merely to obtain that history with the observed `FLOW_VIEW` parameters. This corrects the earlier assumption that workflow history necessarily requires an extra endpoint.

The visible flow-view link targets:

```text
/general/approve_center/list/flow_view/?RUN_ID=216230&FLOW_ID=178
```

This investigation did not capture that page's child requests.

## Verified form field mapping from response HTML

| Field | OA identifier | Notes |
|---|---|---|
| Employee internal ID | DATA_1 | Numeric HR employee ID; use for ownership, not employee code |
| Employee name | DATA_1_name | Span containing the selected employee's display name |
| Employee code | DATA_2 | Employee ID label refers to the human-readable code |
| Department | DATA_3 | Department display name in observed response |
| Position | DATA_4 | Text |
| Application date | DATA_5 | YYYY/MM/DD; observed hidden input has unquoted `type=hidden` |
| Work start date | DATA_6 | YYYY/MM/DD |
| Work end date | DATA_7 | YYYY/MM/DD |
| Rest start date | DATA_8 | YYYY/MM/DD |
| Rest end date | DATA_9 | YYYY/MM/DD |
| Swapped days | DATA_10 | Inclusive work-day count, computed and readonly |
| Work location | DATA_11 | Text |
| Reason for swap | DATA_12 | Text, rendered through hidden input in read-only form |
| Work assignment | DATA_13 | Text |
| Supporting documents | DATA_14 | Upload container DIV_FILEUPLOAD_DATA_14; observed sample has no attachments |
| Employee declaration | DATA_15 | Checkbox and hidden input; checked value `I confirm` |
| Supervisor confirmation | Not yet verified | Visible checked confirmation; do not assume field number |
| Prepared by | SIGN_POS_DATA_18 | Signature metadata attributes |
| User Dept. Section Head approval | SIGN_POS_DATA_19 | Signature metadata attributes |
| Dept. Manager approval | SIGN_POS_DATA_20 | Includes delegation metadata |
| HR review | SIGN_POS_DATA_21 | Blank signer metadata while pending |
| HR Dept. Manager approval | SIGN_POS_DATA_22 | Template contains this approval; not yet reached in sample history |

Signature position elements expose `sign_date`, `sign_english_name`, `sign_be_depute`, and `sign_be_depute_user`. Extract display metadata only; do not persist signature payloads to employee-facing storage.

Keep work and rest periods separate in the app model. Combining both into an undifferentiated activity-period list would lose the meaning of the swap.

## Workflow observed

The template defines five approval roles:

1. Prepared by.
2. Approved by User Dept. Section Head.
3. Approved by Dept. Manager.
4. Reviewed by HR Department.
5. Approved by HR Dept. Manager.

The sample's executed history contains steps 1–4; step 5 is verified from the form's approval template, not from a completed transition.

- Step 1: Completed; begin 2026/10/09 18:55, end 19:02.
- Step 2: Completed; begin 2026/10/10 08:50, end 08:51.
- Step 3: Transferred to the next step; begin/end 2026/10/10 08:59. Delegation/assigner is recorded separately from the acting signer.
- Step 4: Four individual HR handlers, all `Not Receive` at inspection time. Preserve a collection of handlers, not a single name. The tracking list truncates names with `...`; the form history lists all four.

Important: `g_prcs_id=1` and `g_flow_prcs=1` in this read-only form identify the viewed process context. They are not proof that the workflow is currently at Step 1.

## Validation endpoint and rules

Found in the actual response's custom JavaScript; its POST was not triggered during this read-only investigation:

```text
POST /general/get_swap_validation_data.php
Content: form fields
run_id=<current run ID or 0>
hr_user_id=<numeric employee internal ID or 0>
```

JavaScript requests JSON using synchronous AJAX (`async: false`). It expects:

```json
{
  "status": 1,
  "today": "YYYY/MM/DD",
  "ranges": [
    {
      "work_start_date": "YYYY/MM/DD",
      "work_end_date": "YYYY/MM/DD",
      "rest_start_date": "YYYY/MM/DD",
      "rest_end_date": "YYYY/MM/DD"
    }
  ]
}
```

This shape is inferred from the consuming JavaScript, not a captured endpoint response. Failure may supply `message`.

Observed client validation logic:

- Parse real calendar dates in YYYY/MM/DD or YYYY-MM-DD format.
- End dates must not precede their corresponding start dates.
- Work and rest ranges cannot overlap.
- Every work date must be Friday or Saturday.
- Rest dates cannot be Friday or Saturday.
- Work and rest ranges must have equal inclusive day counts.
- Every supplied swap date must be later than the server's `today`; the UI describes this as submission at least one day before the earliest date.
- Reject overlap with either work or rest periods of an existing Approving or Approved application for the selected employee.
- Invalid existing dates or invalid validation response cause a validation failure.
- Validation hooks include the parent Submit button (`#onekey_next`) mouseover and G_SAVE_FORM_CHECK_OPTION registration. Server-side enforcement has not been verified.

## Implementation implications and remaining capture

- Add FLOW_ID 178 to the application-list filter and add a dedicated type; current configured flow IDs omit 178.
- Parse DATA_1/DATA_1_name, not DATA_37 used by leave/overtime.
- Support quoted and unquoted hidden-input attributes (DATA_5 and DATA_14 show unquoted attributes).
- Refresh workflow history for active applications; details currently marked COMPLETE are otherwise skipped on subsequent refreshes.
- Capture the tracking JSON before assuming it shares Have Done's cell indexes: the live tracking grid visibly has a different set of columns.
- Verify supervisor confirmation identifier, employee-selector endpoint/configuration, and attachment upload/download shape with an editable form.
- Create/save/submit endpoints and payloads for FLOW_ID 178 remain unverified. Do not reuse another form's payload without capturing a designated draft interaction.
- No native app type or parser implementation was added in this investigation.

## Draft creation capture (2026-10-10)

The user opened a new blank swap draft through the OA UI. DevTools retained the creation request:

```text
GET /general/approve_center/new/edit.php?from=affairs&FLOW_ID=178&AUTO_NEW=1
Response: 302 Moved Temporarily
Query parameters: from=affairs, FLOW_ID=178, AUTO_NEW=1
```

This specific UI path uses GET with AUTO_NEW=1, rather than the POST/AUTO_NEW=2 plugin path documented for other application types. No form-data payload was present in this creation request.

Resulting blank draft:

```text
RUN_ID=216255
FLOW_ID=178
PRCS_ID=1
FLOW_PRCS=1
PRCS_KEY_ID=27495003
GET /general/approve_center/list/input_form/work_handle.php?actionType=handle&menu_flag=&run_id=216255&prcs_key_id=27495003&flow_id=178&prcs_id=1&flow_prcs=1&AUTO_NEW=1&getdata_search=&=&contact_id=0&general_director_assistant_is_read=&op_id=&op_time=
```

The editable form has employee selector, employee code, department, position, application date, four swap date controls, computed swapped days, location, reason, assignment, attachment picker, employee declaration, supervisor confirmation, and Save/Submit/Cancel actions. The draft is currently at Step1: Prepared by. Save payload capture is pending the user's form entry. Network recording and Keep log were verified enabled.

## Filled draft save capture

Observed while the user filled real draft 216255. Employee-specific text, identifiers and credentials are not retained here.

```text
POST /general/approve_center/list/input_form/input_submit.php
Content-Type: multipart/form-data
Response: HTTP 200
```

Captured form parameters include RUN_ID=216255, FLOW_ID=178, PRCS_ID=1, FLOW_PRCS=1, PRCS_KEY_ID=27495003, AUTO_NEW=1, SAVE_FLAG=1. PRCS_TO, PRCS_CHOOSE, MENU_FLAG, FLOW_PRCS_LAST, action_flag, op_id and op_time were present with no displayed values. The field payload included DATA_1–DATA_16 (with numeric ordering matching the field map); DATA_15 occurred twice with `I confirm`, and DATA_16 was blank (supervisor confirmation unchecked). Thus the supervisor confirmation identifier is now verified as DATA_16. Attachment fields included ATTACHMENTDATA_14_0, DATA_14, ATTACHMENT_ID_OLD_DATA_14, and ATTACHMENT_NAME_OLD_DATA_14; no file was selected.

Date sample: DATA_5=2026/10/10, DATA_6=DATA_7=2026/10/16, DATA_8=DATA_9=2026/10/11, DATA_10=1. Rest dates can precede the swapped work date in the observed saved record; all are later than server today.

Response executes `parent['turnCallback']` with:

```json
{
  "status": "update",
  "onekey_next_flag": 0,
  "one_key_distribute_flag": 0,
  "flowId": "178",
  "prcsId": "1",
  "flowPrcs": "1",
  "runId": "216255",
  "prcsKeyId": "27495003",
  "msg": "Save success",
  "op_id": null,
  "op_time": null,
  "work_level": "0",
  "signRefresh": true
}
```

It reloads work_handle.php with SAVE_FLAG=1 and connstatus=1. This confirms a successful save only, not a workflow transition. The form still displays Step1 and Submit/Save controls. The date-validation request and record_op_time/update_op_time requests were also present. Operator selection and final submission are not yet captured; no conclusion about IE-free final submission follows from this save.


## Tracking response verified 2026-10-10 (implementation check)

The live Tracking endpoint returns named objects, not Have Done's `cell` array. Fields verified in HTTP 200 JSON:

- `run_id`, `flow_id`, `run_name` (HTML link), `flow_status` (HTML font).
- `current_work_step` (HTML flow-chart link) is the current approval step.
- `user_name` contains a span whose `title` includes the complete handler list separated by `<br>`; visible text may be truncated.
- `handling_time`, `status`, `opration` (OA's spelling).
- `id` equals RUN_ID here; it is not PRCS_KEY_ID. Tracking's `view_work` link supplies blank process-key and process values.

Live check: swap 216255 was at Step2: Approved by User Dept. Section Head; overtime 216234 was at Step3: Reviewed by HR Department. No workflow was changed during this check.

## Implemented app support

Shared desktop / Android / iOS code now includes FLOW_ID 178 discovery, swap request models and repository, an employee/date-picker creation form, and an all-dates list grouped by To do / In progress / Completed. The form has no attachment control and requires the employee declaration. Department is preserved from OA's editable form default. OA's validation contract is checked before saving, and only an explicit matching Save success callback confirms a save. Failed saves reuse the created draft.

Active swap details refresh with application sync. Current step and full handler tooltip text refresh from list metadata. Final IE/operator selection submission remains deferred. App-created drafts have not yet been verified through a live save; existing user-created save capture supplies the multipart mapping.
