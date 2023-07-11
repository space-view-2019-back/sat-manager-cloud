package com.ht.cloud.service;

import com.ht.cloud.dto.QuerySatelliteDataDTO;
import com.ht.cloud.entity.BPkg;
import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.vo.SelectVO;

import java.util.List;
import java.util.Map;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author wang
 * @since 2022-11-17
 */
public interface IBPkgService extends IService<BPkg> {

    List<SelectVO> getPackageList(QuerySatelliteDataDTO query,boolean init);
}
