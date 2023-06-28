package com.ht.cloud.service;

import com.ht.cloud.dto.QuerySatelliteDataDTO;
import com.ht.cloud.entity.BParam;
import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.vo.SelectVO;

import java.util.List;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author wang
 * @since 2022-11-22
 */
public interface IBParamService extends IService<BParam> {

    List<SelectVO> getParamList(QuerySatelliteDataDTO query);

    List<SelectVO> getComParamTree(QuerySatelliteDataDTO query);
}
