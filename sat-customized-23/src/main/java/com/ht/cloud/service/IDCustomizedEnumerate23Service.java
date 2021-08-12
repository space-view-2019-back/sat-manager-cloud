package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.entity.DCustomizedEnumerate23;

import java.util.List;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-07-20
 */
public interface IDCustomizedEnumerate23Service extends IService<DCustomizedEnumerate23> {
    String getValue(String labelName);

    List<DCustomizedEnumerate23> queryByAllLabel(Long satelliteId);
}
