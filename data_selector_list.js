jQuery(document).ready(function () {
    window.SELECTED_ID = $TO_ID.val();

    jQuery.each(FILTER_BYFORM_CTRL, function (index, filter) {
        var $ObjFilterCtrl = jQuery('#search_area').find('[name='+filter.field+']');
        var $ObjFormCtrl = window.opener.jQuery('[name='+filter.value+']');

        if($ObjFormCtrl.length <=0) {return true;}

        var formCtrlVal = $ObjFormCtrl.val();

        if($ObjFilterCtrl.length >= 1) {
            var tagName = $ObjFilterCtrl.prop("tagName").toLowerCase();
            var tagType = $ObjFilterCtrl.prop("type").toLowerCase();
            if(tagName=='input' && (tagType == 'radio' || tagType == 'checkbox')) {
                jQuery('#search_area').find('[name='+filter.field+'][value="'+formCtrlVal+'"]').prop('checked', true);
            } else {
                jQuery('#search_area').find('[name='+filter.field+']').val(formCtrlVal);
            }
        }
    });

    query();
    jQuery(window).resize((function (t1, t2) {
        return function () {
            t1 && clearTimeout(t1);
            t2 && clearTimeout(t2);
            t1 = setTimeout(setTimeoutgetGridTableSize, 300);
            t2 = setTimeout(setTimeoutgetGridTableSize, 600);
            //用两个定时器是因为精灵调整大小的api，在调整窗口的过程中就可能触发resize事件，而不是调整结束后
        }
    })());

    jQuery('#advSearchBtn').click(function () {
        query();
    });
});

function getLogGridTableSize() {

    var size = {};

    size.vHeight = jQuery(window).height() - jQuery('.search_area').outerHeight(true) - jQuery('.data-operation').outerHeight(true) - 80;
    size.vWidth = jQuery("body").width() - 52;

    return size;
}

//JS延迟算宽高
function setTimeoutgetGridTableSize() {
    var sizeArr = getLogGridTableSize();

    if (jQuery("#gridTable").getGridParam("records") == 0) {
        jQuery("#gridTable").jqGrid('setGridWidth', sizeArr.vWidth);

    } else {

        jQuery("#gridTable").jqGrid('setGridWidth', sizeArr.vWidth);
        jQuery("#gridTable").jqGrid('setGridHeight', sizeArr.vHeight);

    }
}

function query() {
    var searchStr = getSearchStr();
    var sizeArr = getLogGridTableSize();
    jQuery.getJSON("data/getcolumns.php", {
            "date": Date.parse(new Date()),
            'vWidth': sizeArr.vWidth,
            'list_id': LIST_ID,
        },
        function (columns) {

            jQuery("#gridTable").GridUnload();
            jQuery.each(columns.fields, function (i, t) {
                if (t.sortable == "") {
                    columns.fields[i].sortable = false;
                } else if (t.checkable == "") {
                    columns.fields[i].checkable = false;
                } else if (t.resizable == "") {
                    columns.fields[i].resizable = false;
                }
                columns.fields[i].hidden = (t.hidden === 'true' ? true : false);
                columns.fields[i].title = (t.title === 'false' ? false : true);
                columns.fields[i].editable = columns.fields[i].editable == 1 ? true : false;//坑爹的array_to_json方法 只能这么处理一下了
            });
            var url = 'data/getdata.php?' + searchStr+'&list_id='+LIST_ID+'&_curr_flow_id='+FLOW_ID+'&_curr_run_id='+RUN_ID;
            jQuery("#sorry").css('display', 'none');

            if (typeof ROWNUMBER == 'undefined') {
                ROWNUMBER = 10;
            }
            if (typeof (onlyOnePage) != 'undefined' && onlyOnePage === true) {
                ROWNUMBER = -1;//在1页内显示所有数据
            }

            jQuery("#gridTable").jqGrid({
                datatype: "json",
                mtype: 'POST',//注释掉此行可看到传递到后台的参数
                url: url,
                height: sizeArr.vHeight,
                width: sizeArr.vWidth,
                shrinkToFit: true, //用于控制列宽是否按比例进行计算
                colModel: columns.fields,
                sortorder: 'DESC',
                viewsortcols: [true, 'vertical', true],
                jsonReader: {
                    root: "rows",
                    page: "page",
                    total: "total",
                    records: "records",
                    repeatitems: false
                },
                multiselect: false,
                multiselectWidth: 30,
                multiboxonly: true,
                subGridWidth: 30,
                rowNum: ROWNUMBER,
                rowList: [10, 20, 30, 40, 50, 60, 70, 80, 90, 100],
                pager: "#pager",
                postData: getFormCtrlVal(),
                loadBeforeSend: function () {
                    jQuery('#cb_gridTable').hide();
                    jQuery("th span.ui-jqgrid-resize").text('');//去掉表头中那个span的空格，使表头可以居中显示
                    jQuery('#gbox_gridTable').css('margin', '0 auto');//列表居中
                },
                loadComplete: function (xhr) {
                    jQuery("td[aria-describedby=gridTable_OPERATION]").removeAttr("title");
                    jQuery("#gridTable").find("tr:even").addClass("alt");
                    jQuery("#gridTable").addClass("word_wrap");
                    jQuery('#current_page').html(jQuery(this).getGridParam("page"));
                    jQuery('#total_page').html(jQuery('#sp_1_pager').html());
                    jQuery('#total_records').html(jQuery(this).getGridParam("records"));

                    if (jQuery(this).getGridParam("records") == 0) {
                        jQuery("#sorry").attr({style: "margin-top:20px;display:block"});
                        jQuery("#gridTable").jqGrid('setGridHeight', 0);
                    } else {
                        jQuery(window).resize();
                        jQuery("#sorry").css('display', 'none');
                    }
                    if (typeof (onlyOnePage) != 'undefined' && onlyOnePage === true) {
                        //如果是全部显示在1页 则不需要分页功能
                    } else {
                        loadPager();
                    }

                    if(window.SELECTED_ID !== '') {
                        var rowArr= jQuery("#gridTable").jqGrid('getDataIDs');
                        jQuery.each(rowArr, function (index, id) {
                            var rowData = jQuery("#gridTable").jqGrid('getRowData', id);
                            eval("rowData['__ext_data']="+rowData['__ext_data']);
                            var item_id = rowData['__ext_data'][LIST_CONF.record_key]['value'];
                            if(item_id == window.SELECTED_ID) {
                                jQuery('#gridTable').find('tr.jqgrow[id='+id+']').addClass('ui-state-highlight');
                                return false;
                            }
                        });
                    }
                },
                resizeStop: function (newWidth, index) {
                    var colName = jQuery("#gridTable").getGridParam('colModel')[index].name;
                },
                onSelectRow: function (rowId, stauts, e) {

                    var data_mark = $TO_ID.attr('name');
                    var rowData = jQuery("#gridTable").jqGrid('getRowData',rowId);
                    eval("rowData['__ext_data']="+rowData['__ext_data']);

                    if(!stauts) {
                        jQuery('#gridTable').find('tr.jqgrow[id='+rowId+']').removeClass('ui-state-highlight');
                        opener.DataClear(data_mark);
                        window.SELECTED_ID='';
                        return true;
                    } else {
                        jQuery('#gridTable').find('tr.jqgrow').removeClass('ui-state-highlight');
                        jQuery('#gridTable').find('tr.jqgrow[id='+rowId+']').addClass('ui-state-highlight');
                    }

                    // 回填选择控件
                    var view_page_URL = LIST_CONF.view_page_URL;
                    jQuery.each(LIST_CONF.list_column, function(index, elem){
                        var ret = new RegExp('\\{'+elem.db_column_name+'\\}');
                        view_page_URL = view_page_URL.replace(ret, rowData[elem.db_column_name]);
                    });
                    $TO_ID.val(rowData['__ext_data'][LIST_CONF.record_key]['value']);

                    if(ALLOW_LINK) {
                        $TO_NAME.html('<a href="javascript:;" onclick="openDataViewPageURL(\''+view_page_URL+'\')">'+rowData[LIST_CONF.record_name]+'</a>');
                    } else {
                        $TO_NAME.html('<a class="no_link">'+rowData[LIST_CONF.record_name]+'</a>');
                    }

                    // 回填各控件
                    if(LIST_BACKFILL) {
                        jQuery.each(LIST_BACKFILL, function (index, elem) {
                            jQuery.each(PARENT_WINDOW.fields_event_config,function (index1, ctrl) {
                                if(elem.backfill_conf.value_field == '') return true;
                                var backfill_value = rowData['__ext_data'][elem.backfill_conf.value_field]['value'];
                                var backfill_value_trans = rowData['__ext_data'][elem.backfill_conf.value_field]['trans_val'];

                                if(ctrl.id == elem.ctrl_type && ctrl.writable) {
                                    if(ctrl.type == "TTextareaCtrl" && ctrl.rich==1) { // 富文本
                                        if(elem.backfill_conf.value_field_trans == 'true') {
                                            var value = backfill_value_trans;
                                        } else {
                                            var value = backfill_value;
                                        }
                                        PARENT_WINDOW.UE.getEditor('TD_HTML_EDITOR_'+ctrl.id).setContent(value);
                                    }else if(ctrl.type == "TTextareaCtrl" ||
                                        ctrl.type == "TTextCtrl" ||
                                        ctrl.type == "TSelectCtrl" ||
                                        ctrl.type == "TCalendarCtrl" ||
                                        ctrl.type == "TUserPositionSelectCtrl"
                                    ) {
                                        if(elem.backfill_conf.value_field_trans == 'true') {
                                            var value = backfill_value_trans;
                                        } else {
                                            var value = backfill_value;
                                        }
                                        $CONTEXT.find("[name="+ctrl.id+"]").val(value);
                                    } else if(ctrl.type == "TRadioCtrl") {
                                        if(elem.backfill_conf.value_field_trans == 'true') {
                                            var value = backfill_value_trans;
                                        } else {
                                            var value = backfill_value;
                                        }
                                        $CONTEXT.find("[name="+ctrl.id+"][value='"+value+"']").prop('checked', true);
                                    } else if(ctrl.type == "TCheckboxCtrl") {
                                        if(elem.backfill_conf.value_field_trans == 'true') {
                                            var value = backfill_value_trans;
                                        } else {
                                            var value = backfill_value;
                                        }
                                        var arr_backfill_value = value.split(elem.backfill_conf.delimiter);
                                        jQuery.each(arr_backfill_value,function(index,val){
                                            $CONTEXT.find("[name="+ctrl.id+"][value='"+val+"']").prop('checked', true);
                                        });
                                    } else if(ctrl.type == "TMacroCtrl" ) {
                                        if(ctrl.tag == "input" ||
                                            ctrl.tag == "select"
                                        ) {
                                            if(elem.backfill_conf.value_field_trans == 'true') {
                                                var value = backfill_value_trans;
                                            } else {
                                                var value = backfill_value;
                                            }
                                            $CONTEXT.find("[name="+ctrl.id+"][value='"+value+"']").prop('checked', true);
                                        }
                                    } else if(ctrl.type == "TUserSelectCtrl" || ctrl.type == "TDeptSelectCtrl") {
                                        if(elem.backfill_conf.value_field_trans == 'true') {
                                            var value = backfill_value_trans;
                                        } else {
                                            var value = backfill_value;
                                        }
                                        var backfill_name = rowData['__ext_data'][elem.backfill_conf.name_field]['value'];
                                        var backfill_name_trans = rowData['__ext_data'][elem.backfill_conf.name_field]['trans_val'];
                                        if(elem.backfill_conf.name_field_trans == 'true') {
                                            var name = backfill_name_trans;
                                        } else {
                                            var name = backfill_name;
                                        }
                                        $CONTEXT.find("[name="+ctrl.id+"]").val(name);
                                        $CONTEXT.find("[name="+ctrl.id+"_ID]").val(value);
                                    } else if(ctrl.type == "TDataSelectorCtrl") {
                                        if(elem.backfill_conf.value_field_trans == 'true') {
                                            var value = backfill_value_trans;
                                        } else {
                                            var value = backfill_value;
                                        }
                                        var $ObjName = $CONTEXT.find("#"+ctrl.id+"_name");
                                        var isAllowLink = $ObjName.attr('_data_allow_link');
                                        var listId = $ObjName.attr('_data_list_id');

                                        if(value!='') {
                                            jQuery.ajax({
                                                "url" : "/module/data_selector/data/getLink.php",
                                                "data" : {
                                                    "listId" : listId,
                                                    "isAllowLink" : isAllowLink,
                                                    "itemId" : value
                                                },
                                                "async" : false,
                                                "type" : "GET",
                                                "success" : function (rst) {
                                                    if(rst!='') {
                                                        $CONTEXT.find("#"+ctrl.id+"_name").html(rst);
                                                        $CONTEXT.find("input[name="+ctrl.id+"]").val(value);
                                                    } else {
                                                        //window.opener.alert('Form field ['+ctrl.title+']: Illegal value cannot be backfilled.' );
                                                    }
                                                }
                                            });
                                        }
                                    } else if(ctrl.type == "TMultiDataSelectorCtrl") {
                                        if(elem.backfill_conf.value_field_trans == 'true') {
                                            var value = backfill_value_trans;
                                        } else {
                                            var value = backfill_value;
                                        }
                                        var $ObjName = $CONTEXT.find("#"+ctrl.id+"_name");
                                        var isAllowLink = $ObjName.attr('_data_allow_link');
                                        var listId = $ObjName.attr('_data_list_id');
                                        var displayType = $ObjName.attr('_data_display_type');

                                        if(value!='') {
                                            jQuery.ajax({
                                                "url" : "/module/multi_data_selector/data/getLink.php",
                                                "data" : {
                                                    "listId" : listId,
                                                    "isAllowLink" : isAllowLink,
                                                    "itemId" : value,
                                                    "displayType" : displayType,
                                                    "ctrlId" : ctrl.id
                                                },
                                                "async" : false,
                                                "type" : "GET",
                                                "success" : function (rst) {
                                                    if(rst!='') {
                                                        $CONTEXT.find("#"+ctrl.id+"_name").html(rst);
                                                        $CONTEXT.find("input[name="+ctrl.id+"]").val(value);
                                                    } else {
                                                        //window.opener.alert('Form field ['+ctrl.title+']: Illegal value cannot be backfilled.' );
                                                    }
                                                }
                                            });
                                        }

                                    }
                                }
                            });
                        });
                    }
                    if(window.G_SHOULD_CLOSE === true){
                        if (fa_vowd_flag == 1){
                            window.opener.VowdBackfillContractInfo(CTRL_ID);
                        }
                        if (pl_budget_execution_flag == 1){
                            window.opener.TPLBudgetExecutionBackfillBudgetInfo(CTRL_ID);
                        }
                        window.close();
                    }
                },
                ondblClickRow: function (rowId) {
                    var data_mark = $TO_ID.attr('name');
                    var rowData = jQuery("#gridTable").jqGrid('getRowData',rowId);
                    eval("rowData['__ext_data']="+rowData['__ext_data']);

                    if(rowData['__ext_data'][LIST_CONF.record_key]['value'] == window.SELECTED_ID) {
                        jQuery('#gridTable').find('tr.jqgrow[id='+rowId+']').removeClass('ui-state-highlight');
                        opener.DataClear(data_mark);
                        window.SELECTED_ID='';
                        return true;
                    }

                    // 回填选择控件
                    var view_page_URL = LIST_CONF.view_page_URL;
                    jQuery.each(LIST_CONF.list_column, function(index, elem){
                        var ret = new RegExp('\\{'+elem.db_column_name+'\\}');
                        view_page_URL = view_page_URL.replace(ret, rowData[elem.db_column_name]);
                    });
                    $TO_ID.val(rowData['__ext_data'][LIST_CONF.record_key]['value']);

                    if(ALLOW_LINK) {
                        $TO_NAME.html('<a href="javascript:;" onclick="openDataViewPageURL(\''+view_page_URL+'\')">'+rowData[LIST_CONF.record_name]+'</a>');
                    } else {
                        $TO_NAME.html('<a class="no_link">'+rowData[LIST_CONF.record_name]+'</a>');
                    }

                    // 回填各控件
                    if(LIST_BACKFILL) {
                        jQuery.each(LIST_BACKFILL, function (index, elem) {
                            jQuery.each(PARENT_WINDOW.fields_event_config,function (index1, ctrl) {
                                if(elem.backfill_conf.value_field == '') return true;
                                var backfill_value = rowData['__ext_data'][elem.backfill_conf.value_field]['value'];
                                var backfill_value_trans = rowData['__ext_data'][elem.backfill_conf.value_field]['trans_val'];

                                if(ctrl.id == elem.ctrl_type && ctrl.writable) {
                                    if(ctrl.type == "TTextareaCtrl" && ctrl.rich==1) { // 富文本
                                        if(elem.backfill_conf.value_field_trans == 'true') {
                                            var value = backfill_value_trans;
                                        } else {
                                            var value = backfill_value;
                                        }
                                        PARENT_WINDOW.UE.getEditor('TD_HTML_EDITOR_'+ctrl.id).setContent(value);
                                    }else if(ctrl.type == "TTextareaCtrl" ||
                                        ctrl.type == "TTextCtrl" ||
                                        ctrl.type == "TSelectCtrl" ||
                                        ctrl.type == "TCalendarCtrl" ||
                                        ctrl.type == "TUserPositionSelectCtrl"
                                    ) {
                                        if(elem.backfill_conf.value_field_trans == 'true') {
                                            var value = backfill_value_trans;
                                        } else {
                                            var value = backfill_value;
                                        }
                                        $CONTEXT.find("[name="+ctrl.id+"]").val(value);
                                    } else if(ctrl.type == "TRadioCtrl") {
                                        if(elem.backfill_conf.value_field_trans == 'true') {
                                            var value = backfill_value_trans;
                                        } else {
                                            var value = backfill_value;
                                        }
                                        $CONTEXT.find("[name="+ctrl.id+"][value='"+value+"']").prop('checked', true);
                                    } else if(ctrl.type == "TCheckboxCtrl") {
                                        if(elem.backfill_conf.value_field_trans == 'true') {
                                            var value = backfill_value_trans;
                                        } else {
                                            var value = backfill_value;
                                        }
                                        var arr_backfill_value = value.split(elem.backfill_conf.delimiter);
                                        jQuery.each(arr_backfill_value,function(index,val){
                                            $CONTEXT.find("[name="+ctrl.id+"][value='"+val+"']").prop('checked', true);
                                        });
                                    } else if(ctrl.type == "TMacroCtrl" ) {
                                        if(ctrl.tag == "input" ||
                                            ctrl.tag == "select"
                                        ) {
                                            if(elem.backfill_conf.value_field_trans == 'true') {
                                                var value = backfill_value_trans;
                                            } else {
                                                var value = backfill_value;
                                            }
                                            $CONTEXT.find("[name="+ctrl.id+"][value='"+value+"']").prop('checked', true);
                                        }
                                    } else if(ctrl.type == "TUserSelectCtrl" || ctrl.type == "TDeptSelectCtrl") {
                                        if(elem.backfill_conf.value_field_trans == 'true') {
                                            var value = backfill_value_trans;
                                        } else {
                                            var value = backfill_value;
                                        }
                                        var backfill_name = rowData['__ext_data'][elem.backfill_conf.name_field]['value'];
                                        var backfill_name_trans = rowData['__ext_data'][elem.backfill_conf.name_field]['trans_val'];
                                        if(elem.backfill_conf.name_field_trans == 'true') {
                                            var name = backfill_name_trans;
                                        } else {
                                            var name = backfill_name;
                                        }
                                        $CONTEXT.find("[name="+ctrl.id+"]").val(name);
                                        $CONTEXT.find("[name="+ctrl.id+"_ID]").val(value);
                                    }else if(ctrl.type == "TDataSelectorCtrl") {
                                        if(elem.backfill_conf.value_field_trans == 'true') {
                                            var value = backfill_value_trans;
                                        } else {
                                            var value = backfill_value;
                                        }
                                        var $ObjName = $CONTEXT.find("#"+ctrl.id+"_name");
                                        var isAllowLink = $ObjName.attr('_data_allow_link');
                                        var listId = $ObjName.attr('_data_list_id');
                                        if(value!='') {
                                            jQuery.ajax({
                                                "url" : "/module/data_selector/data/getLink.php",
                                                "data" : {
                                                    "listId" : listId,
                                                    "isAllowLink" : isAllowLink,
                                                    "itemId" : value
                                                },
                                                "async" : false,
                                                "type" : "GET",
                                                "success" : function (rst) {
                                                    if(rst!='') {
                                                        $CONTEXT.find("#"+ctrl.id+"_name").html(rst);
                                                        $CONTEXT.find("input[name="+ctrl.id+"]").val(value);
                                                    } else {
                                                        //window.opener.alert('Form field ['+ctrl.title+']: Illegal value cannot be backfilled.' );
                                                    }
                                                }
                                            });
                                        }
                                    } else if(ctrl.type == "TMultiDataSelectorCtrl") {
                                        if(elem.backfill_conf.value_field_trans == 'true') {
                                            var value = backfill_value_trans;
                                        } else {
                                            var value = backfill_value;
                                        }
                                        var $ObjName = $CONTEXT.find("#"+ctrl.id+"_name");
                                        var isAllowLink = $ObjName.attr('_data_allow_link');
                                        var listId = $ObjName.attr('_data_list_id');
                                        var displayType = $ObjName.attr('_data_display_type');

                                        if(value!='') {
                                            jQuery.ajax({
                                                "url" : "/module/multi_data_selector/data/getLink.php",
                                                "data" : {
                                                    "listId" : listId,
                                                    "isAllowLink" : isAllowLink,
                                                    "itemId" : value,
                                                    "displayType" : displayType,
                                                    "ctrlId" : ctrl.id
                                                },
                                                "async" : false,
                                                "type" : "GET",
                                                "success" : function (rst) {
                                                    if(rst!='') {
                                                        $CONTEXT.find("#"+ctrl.id+"_name").html(rst);
                                                        $CONTEXT.find("input[name="+ctrl.id+"]").val(value);
                                                    } else {
                                                        //window.opener.alert('Form field ['+ctrl.title+']: Illegal value cannot be backfilled.' );
                                                    }
                                                }
                                            });
                                        }
                                    }
                                }
                            });
                        });
                    }

                    if (fa_vowd_flag == 1){
                        window.opener.VowdBackfillContractInfo(CTRL_ID);
                    }
                   
                    if (pl_budget_execution_flag == 1){
                        window.opener.TPLBudgetExecutionBackfillBudgetInfo(CTRL_ID);
                    }


                    window.close();
                }
            });
        }
    );
}

function getFormCtrlVal() {
    var formCtrlOfDefalutFilter = {};
    jQuery.each(FILTER_BYFORM_CTRL, function (index, filter) {
        var $ObjFormCtrl = window.opener.jQuery('[name='+filter.value+']');

        if($ObjFormCtrl.length <=0) return true;

        formCtrlOfDefalutFilter['formCtrl['+filter.field+']'] = $ObjFormCtrl.val();
    });
    return formCtrlOfDefalutFilter;
}

function loadPager(){

    var selectObj = jQuery("select[class='ui-pg-selbox']");

    if(selectObj && selectObj.length == 1){

        var buttonHtml = selectObj.val()+' rows'+'<span class="caret"></span>';
        jQuery('#pager-selbox').html(buttonHtml);
        jQuery(".pager-selbox-menu").html('');

        selectObj.find("option").each(function(i){

            if(jQuery(this).text() == selectObj.val()){

                return true;

            }

            var liHtml = '<li><a href="#">';
            liHtml += jQuery(this).text()+' rows';
            liHtml += '</a></li>';

            jQuery(".pager-selbox-menu").append(liHtml);
        });

    }

    var currentPage = Math.min(parseInt(jQuery("#gridTable").getGridParam("page")), parseInt(jQuery("#total_page").html()));

    var options = {
        currentPage: currentPage,
        totalPages: jQuery("#total_page").html(),
        onPageClicked: function(e,originalEvent,type,page){
            jQuery('.ui-pg-input').val(page);
            var event_e = jQuery.Event("keydown");
            event_e.keyCode = 13;
            jQuery('.ui-pg-input').trigger(event_e);
        }
    };
    jQuery('#work-pager-block').bootstrapPaginator(options);

}

function getSearchStr()
{
    var $obj = jQuery('#search_area');
    var searchStr = '';
    var SearchFieldArr=[];
    jQuery($obj.find(".search_area_control_group input,select")).each(function(){
        SearchFieldArr.push(jQuery(this).attr('name'));
    });
    var newSearchFieldArr = [];
    for(var i = 0, l = SearchFieldArr.length; i < l; i++) {
        for(var j = i + 1; j < l; j++){
            if (SearchFieldArr[i] === SearchFieldArr[j]){
                j = ++i;
            }
        }
        newSearchFieldArr.push(SearchFieldArr[i]);
    }

    jQuery.each(newSearchFieldArr, function(i, v)
    {

        if(jQuery('#'+v)[0] || jQuery('input[name='+v+']')[0])
        {
            searchStr += "&"+v+"=";
            searchStr += encodeURIComponent(getCtrlVal(v));
        }
    });
    return searchStr;
}

function getCtrlVal(id, obj ){
    var val = '';
    if(typeof obj == 'undefined')
    {
        obj = getCtrlObj(id);

    }

    if(obj != null)
    {
        if(obj[0].type.toLowerCase() == 'checkbox' && obj[0].tagName.toLowerCase() != 'select') // ie8 select 的 type 是 checkbox
        {
            obj.each(function(){
                var $self = jQuery(this);
                if($self.is(':checked'))
                {
                    var valTmp = jQuery.trim($self.val());
                    if(valTmp != '')
                    {
                        val += valTmp + ',';
                    }

                }
            });
            val = val.substr(0, val.length-1);
        }
        else if(obj[0].type.toLowerCase( ) == 'radio')
        {
            //val = $.trim(obj.find(':checked').val());
            var selector = obj.selector+":checked";
            val = jQuery(selector).val();
        }
        else
        {
            val = jQuery.trim(obj.val());
        }
        return val;
    }
    else
    {
        return false;
    }
}
function getCtrlObj (id){
    var obj = jQuery('#' + id);
    if(obj.length == 0) // 判断是否是复选框或单项按钮
    {
        obj = jQuery('input[name=' + id+']');
        if( obj.length > 0 )
        {
            return obj;
        }
        else
        {
            return null;
        }
    }
    else
    {
        return obj;
    }
}
