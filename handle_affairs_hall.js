jQuery(document).ready(function(){
    jQuery('#container_body div.group_row').each(function () { // 设置同一行的块儿等高
        var $group_row = jQuery(this);
        var $left_content = $group_row.find('div.left');
        var $right_content = $group_row.find('div.right');

        var height_left_content = $left_content.height();
        var height_right_content = $right_content.height();
        var max_height = Math.max(height_left_content, height_right_content);

        $left_content.height(max_height);
        $right_content.height(max_height);
    });
    jQuery(window).resize(function(){
        var $container_body = jQuery('#container_body');
        var width_container_body = $container_body.width();
        var layout = $container_body.attr('data_layout');
        var width_content = width_container_body-20; // 内容宽度去掉30的边距

        if(width_content == 0){ // 兼容隐藏的时候宽度获取不正确
            return;
        }

        var width_left = 0;
        var width_right = 0;
        if(layout == 'asymmetry_1v2') { // 不对称布局（4:6），左边1栏，右边两栏
            width_left = width_content*0.4;
            width_right = width_content*0.6;
        } else if(layout == 'equalization_1v1') {
            width_left = width_content*0.5;
            width_right = width_content*0.5;
        } else if(layout == 'asymmetry_2v1') {
            width_left = width_content*0.6;
            width_right = width_content*0.4;
        }

        $container_body.find('div.left').width(width_left);
        $container_body.find('div.right').width(width_right).css('margin-left',width_left+20);
    });
    jQuery(window).resize();
});

function showMoreFlow(flow_sort_id) {
    var $flow_sort_div = jQuery('#'+flow_sort_id);
    var $content_more_div = $flow_sort_div.find('div.content_more');

    if($content_more_div.is(':hidden')) {
        $content_more_div.css('display','table');
        var height_content_more_div = $content_more_div.height();
        var height_flow_sort_div = $flow_sort_div.height();
        $flow_sort_div.height(height_flow_sort_div+height_content_more_div);

        var $group_row = $flow_sort_div.parent();
        var $left_content = $group_row.find('div.left');
        var $right_content = $group_row.find('div.right');

        var height_left_content = $left_content.height();
        var height_right_content = $right_content.height();
        var max_height = Math.max(height_left_content, height_right_content);

        $left_content.height(max_height);
        $right_content.height(max_height);

        jQuery(window).resize(); // 防止出现滚动条导致右侧没有间距
    }
}
function quick_flow(flow_id, flow_name, edit_str, plugin, is_document, doc_flow_type)
{
    if(is_document) { // 公文的新建
        var url = '/general/documentflow/list/document/new/index.php?DOC_FLOW_TYPE='+doc_flow_type+'&FROM_FLAG=affairs_hall&FLOW_ID=' + flow_id;
        new_work(flow_name, url);
    } else { //  审批中心的新建
        var url = '/general/approve_center/new/edit.php?from=affairs&FLOW_ID=' + flow_id;
        if(edit_str != "")
        {
            var msg=sprintf(quick_flow_tips, edit_str);
            if(window.confirm(msg))
            {
                new_work(flow_name, url);
            }
        }
        else if(plugin == 1) // 存在新建插件，加载插件内容并执行
        {
            jQuery('#new_work_plugin').load('get_new_work_plugin.php',{"FLOW_ID":flow_id},function (response) {
                jQuery(this).html(response);

                var beforeCustomScript = jQuery("#createBeforeCustomScript").val();
                if(typeof beforeCustomScript !== 'undefined')
                {
                    var customScriptArr = beforeCustomScript.split(",");
                    var customScript = customScriptArr[0]; // 目前只支持一个触发器

                    if(window[customScript+'_config'] && window[customScript+'_config'].show_modal) {
                        var modal_width = window[customScript+'_config'].modal_config && window[customScript+'_config'].modal_config.width;
                        var modal_top = window[customScript+'_config'].modal_config && window[customScript+'_config'].modal_config.top;
                        var modal_title = window[customScript+'_config'].modal_config && window[customScript+'_config'].modal_config.modal_title;
                        var modal_hide_new_work_ok = false;
                        modal_hide_new_work_ok = window[customScript+'_config'].modal_config && window[customScript+'_config'].modal_config.hide_new_work_ok;

                        if(modal_hide_new_work_ok === true){

                            jQuery("#new_work_ok").attr('disabled','disabled ');
                            jQuery("#new_work_ok").css('display','none');

                        }else {

                            jQuery("#new_work_ok").removeAttr('disabled');
                            jQuery("#new_work_ok").css('display','inline-block');

                        }


                        open_bootcss_modal('myModal_new_work', modal_width, modal_top);
                        jQuery('#new_work_flow_name').text(modal_title);

                        jQuery('#new_work_ok').unbind('click').bind('click',function () {

                            //点击提交按钮后弹出正在保存的提示遮罩层并把提交按钮设置成不可点击的
                            jQuery("#new_work_ok").attr('disabled','disabled ');
                            /*jQuery('#myModal_new_work').css('position',' relative');*/
                            overlay('myModal_new_work');
                            setTimeout(function(){
                            try {
                                if (typeof window[customScript] == 'function') {

                                    if (window[customScript]()) { // 由插件自己报错，不做重复报错
                                        jQuery('#submit_iframe').bind('load', function () {

                                            jQuery(this).unbind('load');
                                            try {
                                                var submit_iframe = window.frames['submit_iframe'];

                                                if (submit_iframe.submit_result.status == '1') {
                                                    jQuery('#new_work_cancel').click();
                                                    jQuery('.modal-backdrop').hide();
                                                    hideOverlay('myModal_new_work');
                                                    if (window.top.bTabStyle) {
                                                        top.openURL('', flow_name, submit_iframe.submit_result.goto_url + '&AUTO_NEW=1&from=affairs');
                                                    }
                                                    else {
                                                        window.location = submit_iframe.submit_result.goto_url + '&AUTO_NEW=1&from=affairs';
                                                    }
                                                } else if (submit_iframe.submit_result.status = '0') {
                                                    alert(submit_iframe.submit_result.msg);
                                                    hideOverlay('myModal_new_work');
                                                } // 其他状态由返回的程序自己处理，比如提示用户后重新提交等
                                                jQuery("#new_work_ok").removeAttr("disabled");
                                            } catch (e) {
                                                //修改提交按钮为可写，隐藏保存等待转圈遮罩层
                                                jQuery("#new_work_ok").removeAttr("disabled");
                                                hideOverlay('myModal_new_work');

                                                alert('Work create field,please try again.');
                                            }
                                        });
                                        jQuery('#new_work_plugin').attr('action', url + '&AUTO_NEW=2').submit();
                                    }else{
                                        //修改提交按钮为可写，隐藏保存等待转圈遮罩层
                                        jQuery("#new_work_ok").removeAttr("disabled");
                                        hideOverlay('myModal_new_work');
                                    }
                                }
                            } catch (e) {
                                //修改提交按钮为可写，隐藏保存等待转圈遮罩层
                                jQuery("#new_work_ok").removeAttr("disabled");
                                hideOverlay('myModal_new_work');

                                alert('Work create field,please try again.');

                            }

                            },500);
                        });
                    }
                }
            });
            /*if(window.confirm(msg))
            {
                new_work(flow_name, url);
            }*/
        }
        else
        {
            new_work(flow_name, url + '&AUTO_NEW=1');
        }
    }
}
function new_work(title, url)
{
    if(window.top.bTabStyle)
    {
        var id = title.replace(/[\s.\\[\]\/{}()|^$?*+]/g,"");
        top.openURL(id, title, url);
    }
    else
    {
        window.location = url;
    }
}