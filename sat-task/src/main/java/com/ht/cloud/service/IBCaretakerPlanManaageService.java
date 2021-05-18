package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.entity.BCaretakerPlanManaage;
import com.ht.cloud.enums.TaskTypeEnum;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author WangHuan
 * @since 2021-04-08
 */
public interface IBCaretakerPlanManaageService extends IService<BCaretakerPlanManaage> {
	
	/**
	 * 自动添加运管人员
	 */
	void autoAssignToCaretakerUser(BCaretakerPlanManaage data);
	
	/**
	 * 手动添加运管人员
	 */
	boolean manuallyAssignToCaretakerUser(BCaretakerPlanManaage data);
	
	
	boolean startPlan(BCaretakerPlanManaage data);
	
	boolean endPlan(BCaretakerPlanManaage data,String message);
}
