# Windows Submit Agent

## Purpose

The Waha OA mobile and desktop application can log in, preserve sessions, list
applications, and create and save drafts. The remaining unsupported operation is
the final workflow submission because Waha uses a Windows-only ActiveX signing
component.

The goal of the Windows Submit Agent is to let the user request submission from
the Waha app while a trusted Windows machine performs the genuine OA signature
and workflow transition.

## Confirmed legacy dependency

The captured OA form declares this ActiveX control:

```html
<object
  id="DWebSignSeal"
  classid="CLSID:77709A87-71F9-41AE-904F-886976F99E3E"
  codebase="/module/websign/WebSign_trial.dll#version=4,5,1,2">
</object>
```

The page rejects browsers that do not expose `window.ActiveXObject`. Submission
then calls methods on `DWebSignSeal`, including:

- `AddSeal`
- `FindSeal`
- `SetCurrTime`
- `SetPosition`
- `SetStoreData`
- `SetSealSignData`
- `SetMenuItem`
- `LockSealPosition`

The component produces an opaque signature value stored in a form field such as
`DATA_20`. That value must not be forged, copied between applications, or
generated outside the authenticated signing component.

## Opening a specific editable application

The application ID shown by Waha is `RUN_ID`, but it is not the only workflow
identifier needed. The application-list response already provides and the local
database already stores:

- `RUN_ID` (`OaApplication.runId`)
- `FLOW_ID` (`OaApplication.flowId`)
- `PRCS_ID` (`OaApplication.processId`, normally `1` for a prepared draft)
- `FLOW_PRCS` (`OaApplication.flowProcess`, normally `1`)
- `PRCS_KEY_ID` (`OaApplication.processKeyId`)

The page that owns the workflow toolbar and the real `Submit` button is:

```text
GET https://oa.petroalwaha.com/general/approve_center/list/input_form/?MENU_FLAG=&RUN_ID=<RUN_ID>&FLOW_ID=<FLOW_ID>&PRCS_ID=<PRCS_ID>&FLOW_PRCS=<FLOW_PRCS>&AUTO_NEW=2&PRCS_KEY_ID=&AUTOMATIC_FLAG=1&from=affairs&AUTO_NEW=1&from=affairs
```

This outer page loads the editable form as its `work_form_data` iframe. The
iframe URL is:

```text
GET https://oa.petroalwaha.com/general/approve_center/list/input_form/work_handle.php?actionType=handle&menu_flag=&run_id=<RUN_ID>&prcs_key_id=<PRCS_KEY_ID>&flow_id=<FLOW_ID>&prcs_id=<PRCS_ID>&flow_prcs=<FLOW_PRCS>&AUTO_NEW=1&getdata_search=&=&contact_id=0&general_director_assistant_is_read=&op_id=&op_time=
```

Opening `work_handle.php` by itself shows the editable fields but not the outer
workflow toolbar. The Windows agent must navigate to the first URL when it needs
the genuine Submit button.

Authentication is not passed as a query parameter. The agent must first place
the active Waha cookie session into the same IE Mode browser profile, or perform
the normal CAPTCHA login in that profile, and then navigate to the outer URL.
At minimum, the valid `PHPSESSID` and the related OA session cookies must be sent
to `oa.petroalwaha.com`.

Observed overtime example:

```text
RUN_ID=205709
FLOW_ID=127
PRCS_ID=1
FLOW_PRCS=1
PRCS_KEY_ID=27291295
```

The corresponding outer page contained
`INPUT#onekey_next.btn.btn-primary.btn-large` with value `Submit`. Its click
handler calls `checkIsIE()`, records `op_id`/`op_time`, sets
`action_flag=NEXT_WORK`, and enters the signing/turn sequence described below.

The app parses these identifiers from each list row in
`OaApplicationRemoteDataSource.toApplication()` and persists them in the Room
application cache. The Windows submit request should therefore send the complete
identifier set instead of only `RUN_ID`.

## Observed submission sequence

The captured JavaScript performs approximately this sequence:

1. Verify that ActiveX is available.
2. Create an operation record through `record_op_time.php`.
3. Set `action_flag` to `NEXT_WORK`.
4. Query `/module/sel_seal/get_user_first_seal_id.php`.
5. Load the authorized seal from `/module/sel_seal/get.php?ID=<seal_id>`.
6. Add and lock the signature through `DWebSignSeal`.
7. Save the signed form through the form's `LV_Submit()` path.
8. Advance the workflow through `../turn/turn_submit.php`.

The browser check and the cryptographic signing operation are separate. Removing
the browser check alone is therefore insufficient.

## Recommended first implementation

Build a small Windows tray application that automates Microsoft Edge in IE Mode.
This is the shortest route to a reliable proof of concept because it preserves
the exact vendor-supported ActiveX environment.

```text
Waha app on phone
        |
        | authenticated submit request
        v
Windows Submit Agent
        |
        | opens the selected OA application in Edge IE Mode
        | requires user confirmation
        | invokes the genuine ActiveX signature and Submit button
        v
Waha OA workflow advances
        |
        v
Result returned to the phone
```

Suggested Windows implementation:

- C# tray application.
- Selenium Internet Explorer Driver configured for Edge IE Mode.
- A persistent Edge profile or a controlled OA login flow.
- A small local job and audit database.
- A private authenticated API reachable through a private network such as
  Tailscale.
- Idempotency keys so the same application cannot be submitted twice.

The agent should run in the logged-in user's desktop session. A traditional
Windows service runs in Session 0 and is unsuitable for interactive ActiveX and
browser components. A service can manage a queue, but a per-user tray helper
must perform the browser/signature interaction.

## Direct COM investigation

After the IE Mode prototype works, inspect whether the ActiveX component can be
hosted or called without Edge.

On the Windows machine where signing already works:

```powershell
reg query "HKCR\CLSID\{77709A87-71F9-41AE-904F-886976F99E3E}" /s
```

Then inspect the registered DLL with OLE/COM Object Viewer and determine:

- The actual `InprocServer32` path.
- Whether the component is 32-bit or 64-bit.
- Whether it exposes a type library.
- Whether it requires an ActiveX container, DOM anchors, or IE security-zone
  state.
- Whether its authorization is tied to the Windows user or machine.

If a callable type library exists, build an x86 .NET Framework WinForms proof of
concept using an STA thread and an ActiveX host. Reproduce the known method
sequence and compare its generated form value with a legitimate IE Mode run.

If the control requires the IE DOM or an ActiveX site, host the legacy Windows
WebBrowser/MSHTML control inside a minimal WinForms window. WebView2 is not a
replacement because it does not host ActiveX controls.

## Security requirements

The submit action applies the user's organizational signature and must be
treated as an approval operation.

- Require explicit confirmation for every submission.
- Keep OA credentials, cookies, API tokens, and signing material out of Git.
- Restrict the agent to a private network and authenticated devices.
- Allow only known OA application identifiers and expected flow types.
- Record the requester, application ID, time, result, and error details.
- Reject stale, duplicated, or replayed requests.
- Never reuse an existing signature blob.
- Confirm company policy before enabling unattended submission.

## Delivery phases

1. Capture one complete successful IE Mode submission and its network sequence.
2. Build a local Windows tray-agent proof of concept.
3. Trigger a test submission locally with explicit confirmation.
4. Add the private phone-to-agent API and result reporting.
5. Integrate the submit command into the Compose Multiplatform application.
6. Investigate direct COM hosting and remove Edge only if it is reliable.

## Success criteria

- A user can select a prepared OA draft on the phone and request submission.
- The Windows machine applies the genuine authorized signature.
- The workflow advances exactly once.
- The phone receives a clear success or failure result.
- No manual Edge navigation is required.
