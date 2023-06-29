package com.ht.cloud.service;

import com.ht.cloud.dto.QuerySatelliteDataDTO;
import com.ht.cloud.entity.BCommand;
import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.vo.SelectVO;

import java.util.List;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author wang
 * @since 2022-11-18
 */
public interface IBCommandService extends IService<BCommand> {

    List<SelectVO> getCmdList(QuerySatelliteDataDTO query);

}
