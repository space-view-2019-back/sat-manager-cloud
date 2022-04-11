package com.sat.etity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DatFileHandle {
	
	private String satName;
	private String srcPath;
	private String copyPath;
	private String reg;
	private long insSecond;
	private String reNameFmt;
	
	public DatFileHandle(String satName, String srcPath, String reg, long insSecond) {
		super();
		this.satName = satName;
		this.srcPath = srcPath;
		this.reg = reg;
		this.insSecond = insSecond;
	}
}
