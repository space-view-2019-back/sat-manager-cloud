package com.ht.cloud.model.bo;

import lombok.Data;

import java.io.Serializable;
import java.util.List;


@Data
public class DingTalkMessage implements Serializable{
	
    /**
	 * 
	 */
	private static final long serialVersionUID = 1L;
	
	/**
	 * 卫星ID
	 */
	private Long satelliteId;
	/**
	 * 标题
	 */
	private String title;
	/**
	 * 内容
	 */
    private String content;
    
    /**
	 * 消息级别 默认0 普通
	 * 1 紧急
	 */
    private Integer level = 0;
    /**
     * 见DingTalkLogEnum
     */
    private Integer type;
    /**
     *  是否@全部
     *  默认false
     */
    private Boolean isAtAll = false;
    
    /**
     * 是否在 title 增加 时间
     * 默认true
     */
    private Boolean isAddTitleAndTime = true;
    /**
     * 需要@ 的联系人
     */
    private List<String> mobileList;
    
    private Boolean showMobileList = true;

    public DingTalkMessage() {
    }

	public DingTalkMessage(Long satelliteId, String title, String content, Integer type) {
		super();
		this.satelliteId = satelliteId;
		this.title = title;
		this.content = content;
		this.type = type;
	}
	
}
