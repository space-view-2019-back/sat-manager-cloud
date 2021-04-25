package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.entity.SCaretakerPlanManaage;
import com.ht.cloud.enums.PlanTypeEnum;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author WangHuan
 * @since 2021-04-08
 */
public interface ISCaretakerPlanManaageService extends IService<SCaretakerPlanManaage> {
	
	/**
	 * 自动添加运管人员
	 */
	void autoAssignToCaretakerUser(SCaretakerPlanManaage data);
	
	/**
	 * 手动添加运管人员
	 */
	boolean manuallyAssignToCaretakerUser(SCaretakerPlanManaage data);
	
	
	boolean startPlan(SCaretakerPlanManaage data);
	
	boolean endPlan(SCaretakerPlanManaage data,String message);
}
