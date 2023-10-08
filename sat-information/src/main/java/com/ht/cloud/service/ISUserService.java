package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.model.entity.SUser;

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
