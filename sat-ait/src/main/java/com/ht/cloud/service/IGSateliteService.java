package com.ht.cloud.service;

import com.ht.cloud.bo.AitDataSourceProperty;
import com.ht.cloud.dto.QuerySatelliteDataDTO;
import com.ht.cloud.entity.GSatelite;
import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.vo.SelectVO;

import java.util.List;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author wang
 * @since 2022-11-17
 */
public interface IGSateliteService extends IService<GSatelite> {

    List<SelectVO> getStyleBatchSateliteList();

    List<SelectVO> filterSateliteList(QuerySatelliteDataDTO query);

    void initDataSource(Long satelliteUID);
}
