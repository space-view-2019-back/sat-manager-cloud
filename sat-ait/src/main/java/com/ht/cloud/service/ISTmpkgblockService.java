package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.dto.QueryPackageDTO;
import com.ht.cloud.entity.STmpkgblock;
import com.baomidou.mybatisplus.extension.service.IService;

import java.util.List;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author wang
 * @since 2022-11-17
 */
public interface ISTmpkgblockService extends IService<STmpkgblock> {

    List<STmpkgblock> listPage(QueryPackageDTO query);
}
