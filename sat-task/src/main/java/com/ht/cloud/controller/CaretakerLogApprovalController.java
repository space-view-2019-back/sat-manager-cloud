package com.ht.cloud.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.entity.BCaretakerLogApproval;
import com.ht.cloud.entity.SCaretakerLog;
import com.ht.cloud.enums.ApprovalStatusEnum;
import com.ht.cloud.service.IBCaretakerLogApprovalService;
import com.ht.cloud.service.ISCaretakerLogService;
import com.ht.cloud.service.feign.SatAuthUserFeignService;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.StpUtil;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletRequest;
import java.time.LocalDateTime;

@RestController
@RequestMapping("/caretakerLogApproval")
public class CaretakerLogApprovalController {
    @Autowired
    private SatAuthUserFeignService satAuthUserFeignService;

    @Autowired
    private IBCaretakerLogApprovalService caretakerLogApprovalService;

    @Autowired
    private ISCaretakerLogService caretakerLogService;

    /**
     * 值班日志审批列表
     *
     * @param condition
     * @param page
     * @return
     */
    @RequestMapping(value = "/list", method = {RequestMethod.POST, RequestMethod.GET})
    @SuppressWarnings("unchecked")
    public CommonResponse<IPage<BCaretakerLogApproval>> list(String condition, String page) {
        Page<BCaretakerLogApproval> pageInfo = JacksonUtil.parseObject(page, Page.class);
        LambdaQueryWrapper<BCaretakerLogApproval> queryWrapper = Wrappers.lambdaQuery();
        if (!StringUtils.isEmpty(condition)) {
            BCaretakerLogApproval queryInfo = JacksonUtil.parseObject(condition, BCaretakerLogApproval.class);
            LocalDateTime[] timeRange = queryInfo.getTimeRange();
            queryWrapper.eq(null != queryInfo.getCaretakerPlanId(), BCaretakerLogApproval::getCaretakerPlanId, queryInfo.getCaretakerPlanId())
                    .between(timeRange != null && timeRange.length == 2, BCaretakerLogApproval::getInsertTime
                            , timeRange == null ? null : timeRange[0], timeRange == null ? null : timeRange[1]);
        }
        queryWrapper.orderByDesc(BCaretakerLogApproval::getInsertTime);
        IPage<BCaretakerLogApproval> queryList = caretakerLogApprovalService.listWithDetailPaging(pageInfo, queryWrapper);
        queryList.getRecords().forEach(item -> {
            item.setCaretakerLogList(caretakerLogService.lambdaQuery().eq(SCaretakerLog::getCaretakerPlanId, item.getCaretakerPlanId()).orderByDesc(SCaretakerLog::getInsertTime).list());
        });
        return CommonResponse.success(queryList);
    }

    /**
     * 审批值班日志
     *
     * @param log
     * @return
     */
    @RequestMapping(value = "/approval", method = {RequestMethod.POST, RequestMethod.GET})
    public CommonResponse<Object> approval(HttpServletRequest request, @RequestBody BCaretakerLogApproval log) {
        if (!ApprovalStatusEnum.REJECT.getCode().equals(log.getApprovalStatus())
                && !ApprovalStatusEnum.APPROVAL.getCode().equals(log.getApprovalStatus())) {
            return CommonResponse.validateError("approvalStatus错误！");
        }
        //获取当前登录用户，并更新
        boolean updateSuccess = caretakerLogApprovalService.lambdaUpdate()
                .eq(BCaretakerLogApproval::getId, log.getId())
                .eq(BCaretakerLogApproval::getApprovalStatus, ApprovalStatusEnum.CONFIRM.getCode())
                .set(BCaretakerLogApproval::getApprovalTime, LocalDateTime.now())
                .set(BCaretakerLogApproval::getApprovalUserId, satAuthUserFeignService.getUserInfo(StpUtil.getToken(request)).getId())
                .set(BCaretakerLogApproval::getApprovalStatus, log.getApprovalStatus())
                .set(!StringUtils.isEmpty(log.getApprovalReply()), BCaretakerLogApproval::getApprovalReply, log.getApprovalReply())
                .update();
        if (!updateSuccess) {
            return CommonResponse.validateError("该数据不能修改");
        }
        //更新成功，标记日志不可再更新
        caretakerLogService.lambdaUpdate()
                .eq(SCaretakerLog::getCaretakerPlanId, log.getId())
                .eq(SCaretakerLog::getFlag, 0)
                .set(SCaretakerLog::getFlag, 1)
                .update();
        return CommonResponse.success();
    }

}
