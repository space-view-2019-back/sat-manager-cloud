package com.ht.cloud.aviator;

import com.googlecode.aviator.annotation.Function;
import com.googlecode.aviator.annotation.Import;
import com.googlecode.aviator.annotation.ImportScope;
import com.ht.cloud.utils.AviatorUtil;
import com.ht.cloud.utils.TelemetryCacheUtil;
import org.springframework.stereotype.Component;

/**
 * @program: sat-manager-cloud
 * @description: Aviator公式解析器
 * @author: JiachengLai
 * @create: 2022-06-23
 **/

@Component
@Import(scopes = {ImportScope.Static}, ns = "$")
public class FormulaParser extends BaseFormulaParser {
    static {
        AviatorUtil.init(BaseFormulaParser.class);
    }

    /**
     * 获取某星遥测参数当前值
     * 表达式示例：$.param(8,XS012)
     */
    @Function(rename = "param")
    public static Double getParamDataValue(Long satelliteId, String paramCode) {
        return TelemetryCacheUtil.getParamValue(satelliteId, paramCode);
    }
}
