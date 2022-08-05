package com.ht.cloud.dto.release;

import com.ht.cloud.entity.SReleaseLog;
import lombok.Data;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.annotation.JsonProperty;

@Data
public class QueryReleaseLogDTO extends  Page<SReleaseLog> {

    /**
     * 标题
     */
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String title;

    /**
     * 内容
     */
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String content;

}
