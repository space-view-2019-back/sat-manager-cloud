package com.ht.cloud.utils;

import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.CharsetUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.extra.pinyin.PinyinUtil;

public class Test {

    public static void main(String[] args) {

        String filePath = "C:\\Users\\AA\\Desktop\\temp.txt",type="5"
                ,otherFmt = "{\"addr\":\"%s\"}"
                ,sqlFmt = "INSERT INTO b_station (\"id\", \"name\", \"code\", \"longitude\", \"latitude\", \"altitude\", \"detail\", \"type\", \"level\", \"site_id\", \"group_type\")" +
                " VALUES (%s, '%s', '%s', %s, %s, 0, '%s', %s, 1, NULL, NULL);";

        FileUtil.readLines(filePath, CharsetUtil.CHARSET_UTF_8).forEach(item->{

           String[] infos =  item.split("@@");
            System.out.println(String.format(sqlFmt,
                    IdUtil.getSnowflake().nextId(),
                    infos[0].trim()+infos[2].trim(),
                    PinyinUtil.getFirstLetter(infos[0].trim()+infos[2].trim(), "").toUpperCase(),
                    0,
                    0,
                    String.format(otherFmt, infos[1].trim()),
                    type
                    ));

        });

    }
}