package com.ht.cloud.vo;

import java.util.HashSet;
import java.util.Set;

import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class WebSocketClientInfo {

    /**
     * 客户端ID
     */
    private String clientId;

    /**
     * 订阅参数Set
     */
    private Set<String> paramsSet = new HashSet<>();

    /**
     * 订阅参数
     */
    private String params;
    
    /**
     * 订阅参数
     */
    private Boolean clearParams = false;

    /**
     * 推送类型
     */
    private String type;

    public WebSocketClientInfo(String clientId) {
        super();
        this.clientId = clientId;
    }

}
