package com.scalar.db.dataloader.core.util;

import java.util.Collection;

/** Utils for collection classes */
public class CollectionUtil { // 集合工具类，提供集合操作的静态方法，用于在scalardb数据加载器核心模块中处理集合相关的通用逻辑

  /**
   * Check if lists are of same length
   *
   * @param collections List of collections
   * @return collections are same length or not
   */
  public static boolean areSameLength(Collection<?>... collections) { // 静态工具方法，用于检查多个集合是否具有相同的长度，支持可变参数，返回布尔值表示所有集合长度是否一致
    int n = collections[0].size(); // 获取第一个集合的长度作为基准长度，用于后续与其他集合进行比较
    for (Collection<?> c : collections) { // 遍历所有传入的集合，使用增强for循环逐个检查每个集合的长度
      if (c.size() != n) { // 如果当前集合的长度与基准长度n不相等，说明集合长度不一致
        return false; // 立即返回false，表示集合长度不相同，无需继续检查剩余集合
      }
    }
    return true; // 所有集合的长度都与基准长度n相等，返回true表示所有集合长度相同
  }
}
