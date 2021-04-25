package com.ht.cloud.bo;

import org.apache.commons.lang3.StringUtils;

import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = false)
public class LoadAttributeBo{
	
	 private String code;
	 private String desc;
	 private String value = StringUtils.EMPTY;

}
