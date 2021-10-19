package com.ht.cloud.service;

import com.ht.cloud.entity.SUser;
import com.baomidou.mybatisplus.extension.service.IService;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author wh
 * @since 2021-06-15
 */
public interface ISUserService extends IService<SUser> {
    
    /**
     * 
     * @return 发令人员集合
     */
    String getSendDirectlyUser();
    
}
