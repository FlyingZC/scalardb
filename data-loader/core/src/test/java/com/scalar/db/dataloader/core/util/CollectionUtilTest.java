package com.scalar.db.dataloader.core.util;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Unit tests for CollectionUtils */ // CollectionUtil类的单元测试类，用于测试集合工具类中的各种方法
class CollectionUtilTest { // 测试类，用于验证CollectionUtil工具类中集合长度比较等方法的正确性

  @Test // JUnit5测试注解，标记该方法为测试方法
  void areSameLength_CollectionsAllSameLength_ShouldReturnTrue() { // 测试方法：验证当两个集合长度相同时，areSameLength方法应返回true
    List<String> listOne = new ArrayList<>(); // 创建第一个空的字符串列表，用于测试
    List<Integer> listTwo = new ArrayList<>(); // 创建第二个空的整数列表，用于测试
    boolean actual = CollectionUtil.areSameLength(listOne, listTwo); // 调用CollectionUtil.areSameLength方法比较两个集合的长度，并将结果保存到actual变量中
    assertThat(actual).isTrue(); // 使用AssertJ断言库验证actual变量的值为true，即两个空集合的长度相同
  } // 测试方法结束

  @Test // JUnit5测试注解，标记该方法为测试方法
  void areSameLength_CollectionsDifferentLength_ShouldReturnFalse() { // 测试方法：验证当两个集合长度不同时，areSameLength方法应返回false
    List<String> listOne = new ArrayList<>(); // 创建第一个空的字符串列表，用于测试
    List<Integer> listTwo = new ArrayList<>(); // 创建第二个空的整数列表，用于测试
    listTwo.add(5); // 向第二个列表中添加一个整数元素5，使其长度变为1，与第一个空列表的长度不同
    boolean actual = CollectionUtil.areSameLength(listOne, listTwo); // 调用CollectionUtil.areSameLength方法比较两个集合的长度，并将结果保存到actual变量中
    assertThat(actual).isFalse(); // 使用AssertJ断言库验证actual变量的值为false，即两个集合的长度不同
  } // 测试方法结束
} // 测试类结束