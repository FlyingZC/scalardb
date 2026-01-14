package com.scalar.db.transaction.singlecrudoperation;

import com.scalar.db.api.DistributedTransactionManager;
import com.scalar.db.common.DecoratedDistributedTransactionManager;

public final class SingleCrudOperationTransactionUtils { // 单次CRUD操作事务工具类，提供静态方法用于判断事务管理器是否为单次CRUD操作类型

  private SingleCrudOperationTransactionUtils() {} // 私有构造函数，防止实例化，确保该类只能作为工具类使用

  public static boolean isSingleCrudOperationTransactionManager( // 判断给定的事务管理器是否为SingleCrudOperationTransactionManager类型，支持直接判断和通过装饰器包装后的判断
      DistributedTransactionManager transactionManager) { // 参数：待判断的分布式事务管理器实例
    if (transactionManager instanceof DecoratedDistributedTransactionManager) { // 如果事务管理器是装饰器包装的类型，需要进一步检查其内部原始事务管理器
      return ((DecoratedDistributedTransactionManager) transactionManager) // 将事务管理器强转为装饰器类型，以便获取其包装的原始事务管理器
              .getOriginalTransactionManager() // 获取装饰器内部包装的原始事务管理器实例
          instanceof SingleCrudOperationTransactionManager; // 判断原始事务管理器是否为SingleCrudOperationTransactionManager类型
    } // 结束装饰器类型的判断逻辑
    return transactionManager instanceof SingleCrudOperationTransactionManager; // 如果不是装饰器类型，直接判断事务管理器是否为SingleCrudOperationTransactionManager类型
  } // 方法结束，返回判断结果
}
