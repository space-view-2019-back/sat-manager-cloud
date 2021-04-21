package com.ht.cloud.bo;

import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 * @program: sat_manager
 * @description:
 * @author: JiachengLai
 * @create: 2020-04-13
 **/

@Data
public class WarningInfo implements Serializable{
    /**
     *
     */
    private static final long serialVersionUID = 1L;

    private String title;
    private String content;
    private Date updateTime;

    public WarningInfo() {
    }

    public WarningInfo(String title, String content, Date updateTime) {
        this.title = title;
        this.content = content;
        this.updateTime = updateTime;
    }
}
