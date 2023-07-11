package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.dto.QueryJoinParamDTO;
import com.ht.cloud.dto.QueryParamDataDTO;
import com.ht.cloud.dto.QueryPkgParamDTO;
import com.ht.cloud.entity.SParadata;
import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.vo.ParamJoinParamVO;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author wang
 * @since 2022-11-17
 */
public interface ISParadataService extends IService<SParadata> {

    List<SParadata> listPage(QueryParamDataDTO query);

    List<SParadata> getParamByPkg(QueryPkgParamDTO query);

    CommonResponse<ParamJoinParamVO> joinParam(QueryJoinParamDTO query);
}
