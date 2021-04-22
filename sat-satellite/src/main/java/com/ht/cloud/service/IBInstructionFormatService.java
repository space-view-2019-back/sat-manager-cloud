package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.entity.BInstructionFormat;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author wh
 * @since 2021-03-24
 */
public interface IBInstructionFormatService extends IService<BInstructionFormat> {
	 /**
	   b_instruction_format 根据 satellite_id 获取对应的BInstructionFormat的对象 
	       *如无缓存，走DB并添加缓存
	  * @param enName
	  * @return
	  */
	BInstructionFormat getEntityByCache(Long satelliteId);
	 
}
