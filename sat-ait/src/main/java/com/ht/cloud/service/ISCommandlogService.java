package com.ht.cloud.service;

import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.dto.PageDTO;
import com.ht.cloud.dto.QueryCmdDTO;
import com.ht.cloud.dto.QueryJoinParamDTO;
import com.ht.cloud.entity.SCommandlog;
import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.vo.CmdLogJoinParamVO;

import java.time.LocalDateTime;
import java.util.List;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author wang
 * @since 2022-11-18
 */
public interface ISCommandlogService extends IService<SCommandlog> {

    PageDTO<SCommandlog> listPage(QueryCmdDTO query);

    CommonResponse<PageDTO<CmdLogJoinParamVO>> joinParam(QueryJoinParamDTO query);

    List<SCommandlog> queryInstructionLogs(String styleCode, LocalDateTime insLogStartTime, LocalDateTime insLogEndTime);
}
