package com.scalar.db.util.groupcommit; // 测试用的分组提交键操作器工具类所在的包

import com.google.common.base.Splitter; // 导入Google Guava的字符串分割工具类
import java.util.List; // 导入Java标准库的List接口
import java.util.concurrent.atomic.AtomicInteger; // 导入Java并发包的原子整数类

class TestableGroupCommitKeyManipulator // 测试用的分组提交键操作器实现类，用于在测试环境中模拟分组提交的键生成和解析逻辑
    implements GroupCommitKeyManipulator<String, String, String, String, String> { // 实现分组提交键操作器接口，所有泛型类型都使用String
  private final AtomicInteger counter = new AtomicInteger(); // 原子计数器，用于生成唯一的父键标识，保证线程安全

  @Override // 重写接口方法，生成父键
  public String generateParentKey() { // 生成一个唯一的父键，格式为4位数字字符串，每次调用计数器自增
    return String.format("%04d", counter.getAndIncrement()); // 使用原子计数器获取并递增当前值，格式化为4位数字字符串作为父键
  }

  @Override // 重写接口方法，组合完整键
  public String fullKey(String parentKey, String childKey) { // 将父键和子键组合成完整的键，使用冒号作为分隔符
    return parentKey + ":" + childKey; // 返回父键和子键通过冒号连接的完整键字符串
  }

  @Override // 重写接口方法，判断是否为完整键
  public boolean isFullKey(Object obj) { // 判断给定的对象是否为有效的完整键，通过检查是否包含冒号分隔符
    if (!(obj instanceof String)) { // 如果对象不是String类型，则不是有效的完整键
      return false; // 返回false表示不是完整键
    }
    String key = (String) obj; // 将对象强制转换为String类型
    return key.contains(":"); // 检查键是否包含冒号分隔符，包含则认为是完整键
  }

  @Override // 重写接口方法，从完整键解析出各个部分
  public Keys<String, String, String> keysFromFullKey(String fullKey) { // 从完整键中解析出父键、子键和完整键本身，返回Keys对象
    List<String> parts = Splitter.on(':').splitToList(fullKey); // 使用Guava的Splitter按冒号分割完整键，得到包含父键和子键的列表
    return new Keys<>(parts.get(0), parts.get(1), fullKey); // 创建Keys对象，第一个元素是父键，第二个是子键，第三个是原始完整键
  }

  @Override // 重写接口方法，从完整键获取用于发射的完整键
  public String emitFullKeyFromFullKey(String s) { // 直接返回传入的完整键，用于发射操作，测试中无需特殊处理
    return s; // 直接返回原始完整键字符串
  }

  @Override // 重写接口方法，从父键获取用于发射的父键
  public String emitParentKeyFromParentKey(String s) { // 直接返回传入的父键，用于发射操作，测试中无需特殊处理
    return s; // 直接返回原始父键字符串
  }
}