package com.ht.cloud.model.bo.excel;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ImportExcelConfig {

    /**
     * 导入Excel配置
     */
    @NotEmpty(message = "Excel配置不能为空")
    private List<ImportExcel> excelCfgList;

    /**
     * 请求地址
     */
    @NotBlank(message = "请求地址不能为空")
    private String reqUrl;

    /**
     * 请求参数，JSON字符串
     */
    @NotBlank(message = "请求参数不能为空")
    private String reqPrams;
    /**
     * 文件名
     */
    @NotBlank(message = "文件名不能为空")
    private String fileName;


    /**
     * 数据取值字段
     */
    private String dataFiled;
}
