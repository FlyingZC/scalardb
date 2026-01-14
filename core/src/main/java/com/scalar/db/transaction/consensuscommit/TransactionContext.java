package com.scalar.db.transaction.consensuscommit; // 共识提交事务上下文包，包含共识提交协议相关的事务上下文类

import com.scalar.db.exception.transaction.CrudException; // 导入CRUD操作异常类，用于处理事务中的CRUD操作异常
import java.util.ArrayList; // 导入ArrayList集合类，用于存储事务中打开的扫描器和恢复结果
import java.util.List; // 导入List接口，用于定义扫描器和恢复结果的列表类型

public class TransactionContext { // 事务上下文类，用于存储共识提交协议下事务的运行时状态信息，包括事务ID、快照、隔离级别、读写模式等核心元数据

  // The transaction ID
  public final String transactionId; // 事务的唯一标识符，用于在整个分布式系统中追踪和区分不同的事务实例

  // The snapshot of the transaction
  public final Snapshot snapshot; // 事务快照对象，记录事务开始时的数据视图，用于实现可重复读等隔离级别，确保事务期间看到一致的数据状态

  // The isolation level of the transaction
  public final Isolation isolation; // 事务隔离级别枚举值，定义了事务之间的隔离程度，包括读已提交、可重复读、可串行化等不同级别

  // Whether the transaction is in read-only mode or not.
  public final boolean readOnly; // 只读模式标志，true表示该事务只执行读取操作，false表示可能执行写操作，只读事务可以进行优化

  // Whether the transaction is in one-operation mode or not. One-operation mode refers to executing
  // a CRUD operation directly through `DistributedTransactionManager` without explicitly beginning
  // a transaction.
  public final boolean oneOperation; // 单操作模式标志，true表示通过DistributedTransactionManager直接执行单个CRUD操作而无需显式开始事务，false表示显式事务模式

  // A list of scanners opened in the transaction
  public final List<ConsensusCommitScanner> scanners = new ArrayList<>(); // 事务中打开的所有扫描器列表，用于跟踪和管理事务期间创建的扫描器资源，确保在事务结束时正确关闭

  // A list of recovery results performed in the transaction
  public final List<RecoveryExecutor.Result> recoveryResults = new ArrayList<>(); // 事务执行期间产生的恢复结果列表，记录恢复执行器处理事务时的恢复操作结果，用于故障恢复场景

  public TransactionContext( // 构造函数，初始化事务上下文对象的所有核心字段
      String transactionId, // 参数：事务ID字符串，唯一标识该事务
      Snapshot snapshot, // 参数：事务快照对象，记录事务开始时的数据状态
      Isolation isolation, // 参数：隔离级别枚举，定义事务的隔离程度
      boolean readOnly, // 参数：只读模式标志，true表示只读事务
      boolean oneOperation) { // 参数：单操作模式标志，true表示单操作事务
    this.transactionId = transactionId; // 将传入的事务ID赋值给成员变量
    this.snapshot = snapshot; // 将传入的快照对象赋值给成员变量
    this.isolation = isolation; // 将传入的隔离级别赋值给成员变量
    this.readOnly = readOnly; // 将传入的只读标志赋值给成员变量
    this.oneOperation = oneOperation; // 将传入的单操作标志赋值给成员变量
  }

  public boolean isSnapshotReadRequired() { // 判断是否需要使用快照读取的方法，用于确定读取操作是否应该使用事务快照
    return isolation != Isolation.READ_COMMITTED; // 返回true表示需要快照读取（隔离级别不是READ_COMMITTED），false表示可以直接读取最新提交的数据（READ_COMMITTED级别）
  }

  public boolean isValidationRequired() { // 判断是否需要进行验证的方法，用于确定事务提交前是否需要执行可串行化验证
    return isolation == Isolation.SERIALIZABLE; // 返回true表示需要验证（隔离级别是SERIALIZABLE），false表示不需要验证（其他隔离级别）
  }

  public boolean areAllScannersClosed() { // 检查事务中所有扫描器是否都已关闭的方法，用于确保资源正确释放
    return scanners.stream().allMatch(ConsensusCommitScanner::isClosed); // 使用流式处理检查扫描器列表中的每个扫描器是否都已关闭，全部关闭返回true，否则返回false
  }

  public void closeScanners() throws CrudException { // 关闭事务中所有扫描器的方法，用于释放资源，可能抛出CRUD异常
    for (ConsensusCommitScanner scanner : scanners) { // 遍历事务中的所有扫描器
      if (!scanner.isClosed()) { // 检查当前扫描器是否未关闭
        scanner.close(); // 如果未关闭则调用close方法关闭扫描器
      } // 结束if条件判断
    } // 结束for循环
  } // 结束方法
}
