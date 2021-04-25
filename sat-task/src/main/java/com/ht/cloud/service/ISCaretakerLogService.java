package com.ht.cloud.service;

import com.ht.cloud.entity.SCaretakerLog;
import com.baomidou.mybatisplus.extension.service.IService;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author WangHuan
 * @since 2021-04-08
 */
public interface ISCaretakerLogService extends IService<SCaretakerLog> {
	
	Long logCount(Long planId,Integer planType);

}
