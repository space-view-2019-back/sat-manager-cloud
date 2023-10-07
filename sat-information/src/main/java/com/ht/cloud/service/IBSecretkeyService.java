package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.entity.BSecretkey;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author wh
 * @since 2021-07-26
 */
public interface IBSecretkeyService extends IService<BSecretkey> {
    
    void  changeSecretKey(Long providerId);
    
    void  validateChangeSecretKey(Long providerId,Long satelliteId); 

}
