package com.scalar.db.dataloader.core.util;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class PathUtilTest { // PathUtil工具类的单元测试类，用于验证路径处理工具方法的各种边界条件和正常场景

  @Test
  void ensureTrailingSeparator_nullPath_returnsEmptyString() { // 测试方法：验证当传入null路径时，ensureTrailingSeparator方法应返回空字符串
    String result = PathUtil.ensureTrailingSeparator(null); // 调用PathUtil的ensureTrailingSeparator方法，传入null参数，获取返回结果
    Assertions.assertEquals("", result); // 断言验证返回结果是否为空字符串，确保null输入得到正确的空字符串处理
  }

  @Test
  void ensureTrailingSeparator_emptyPath_returnsEmptyString() { // 测试方法：验证当传入空字符串路径时，ensureTrailingSeparator方法应返回空字符串
    String result = PathUtil.ensureTrailingSeparator(""); // 调用PathUtil的ensureTrailingSeparator方法，传入空字符串参数，获取返回结果
    Assertions.assertEquals("", result); // 断言验证返回结果是否为空字符串，确保空字符串输入得到正确的处理
  }

  @Test
  void ensureTrailingSlash_pathWithoutTrailingSlash_addsTrailingSeparator() { // 测试方法：验证当路径没有末尾分隔符时，ensureTrailingSeparator方法应添加末尾分隔符
    String path = "/path/to/directory"; // 准备测试用的路径字符串，该路径没有末尾的分隔符
    String expectedResult = "/path/to/directory/"; // 定义期望的测试结果，即原路径加上末尾的分隔符
    String result = PathUtil.ensureTrailingSeparator(path); // 调用PathUtil的ensureTrailingSeparator方法处理路径，获取实际结果
    Assertions.assertEquals(expectedResult, result); // 断言验证实际结果是否与期望结果一致，确保方法正确添加了末尾分隔符
  }

  @Test
  void ensureTrailingSlash_pathWithTrailingSeparator_returnsOriginalPath() { // 测试方法：验证当路径已有末尾分隔符时，ensureTrailingSeparator方法应返回原路径不变
    String path = "/path/to/directory/"; // 准备测试用的路径字符串，该路径已经有末尾的分隔符
    String expectedResult = "/path/to/directory/"; // 定义期望的测试结果，即原路径保持不变
    String result = PathUtil.ensureTrailingSeparator(path); // 调用PathUtil的ensureTrailingSeparator方法处理路径，获取实际结果
    Assertions.assertEquals(expectedResult, result); // 断言验证实际结果是否与期望结果一致，确保方法不会重复添加分隔符
  }
}
