package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.bo.param.ReportQueryBO;
import com.ht.cloud.bo.param.ReportTotalDetailBO;
import com.ht.cloud.entity.BParamReport;
import com.ht.cloud.entity.SUser;
import com.ht.cloud.exception.ParamDataNullException;

import java.util.List;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author wang
 * @since 2023-03-22
 */
public interface IBParamReportService extends IService<BParamReport> {

    List<BParamReport> getParamReportList(Long reportId, SUser loginUser);

    List<BParamReport> getParamReportList(Long reportId,Long satelliteId, SUser loginUser);

    List<List<ReportTotalDetailBO>> calcReport(ReportQueryBO queryBO) throws ParamDataNullException;
}
