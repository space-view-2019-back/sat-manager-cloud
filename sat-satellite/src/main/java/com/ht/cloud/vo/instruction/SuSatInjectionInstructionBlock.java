package com.ht.cloud.vo.instruction;

import lombok.Data;

/**
 * @program: sat_manager
 * @description: 苏丹一号注入数据遥控帧中的"遥控注入数据"
 * @author: JiachengLai
 * @create: 2020-08-20
 **/

@Data
public class SuSatInjectionInstructionBlock {
    private String header; // 主导头
    private String dataField; // 数据域
    private String errorControlCode; // 差错控制域（主导头与数据域中数据按字求异或和）

    public SuSatInjectionInstructionBlock() {
    }
    
    public SuSatInjectionInstructionBlock(String dataField) {
        int length = dataField.length();
        this.header = dataField.substring(0, 10);
        this.dataField = dataField.substring(10, length - 4);
        this.errorControlCode = dataField.substring(length - 4, length);
    }
    
    @Override
    public String toString() {
        return this.header + this.dataField + this.errorControlCode;
    }

}