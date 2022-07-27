package com.ht.cloud.utils.czml.util;

import java.awt.*;
import java.util.Random;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-06-09
 **/

public class ColorGenerator {
    private static String[] colors = new String[]{"#39add1", "#3079ab", "#c25975", "#e15258", "#f9845b", "#838cc7", "#7d669e", "#53bbb4", "#51b46d", "#e0ab18", "#f092b0", "#b7c0c7"};

    public ColorGenerator() {
    }

    public static Color getRandomColor() {
        String color = "";
        Random randomGenerator = new Random();
        int randomNumber = randomGenerator.nextInt(colors.length);
        color = colors[randomNumber];
        return Color.decode(color);
    }
}
