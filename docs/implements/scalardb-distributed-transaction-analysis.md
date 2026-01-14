# ScalarDB 分布式事务实现机制详细分析

## 概述

ScalarDB 是一个分布式事务数据库，它通过共识提交(Consensus Commit)协议实现了跨多个存储系统的ACID事务特性。本文档深入分析ScalarDB中分布式事务的实现机制，特别关注全局可见性的保证机制。

## 1. 项目架构与核心模块

### 1.1 核心模块结构

ScalarDB的分布式事务功能主要集中在以下核心模块：

```
com.scalar.db.transaction.consensuscommit/
├── ConsensusCommit.java              # 主事务实现类
├── Coordinator.java                  # 事务协调器
├── CommitHandler.java                # 提交处理器
├── RecoveryHandler.java              # 恢复处理器
├── TransactionContext.java           # 事务上下文
├── Snapshot.java                     # 事务快照管理
├── TransactionResult.java            # 事务结果封装
├── PrepareMutationComposer.java      # 准备阶段变更组合器
├── CommitMutationComposer.java       # 提交阶段变更组合器
└── RollbackMutationComposer.java     # 回滚阶段变更组合器
```

### 1.2 核心接口设计

ScalarDB提供了两个主要的事务接口：

- **DistributedTransaction**: 标准的分布式事务接口，提供自动提交功能
- **TwoPhaseCommitTransaction**: 基于两阶段提交协议的事务接口，提供更细粒度的控制

## 2. 共识提交(Consensus Commit)协议

### 2.1 协议概述

共识提交协议是ScalarDB的核心事务协议，它基于两阶段提交(2PC)协议，但进行了重要优化：

1. **无单点故障**: 通过将协调器状态存储在底层存储系统中，避免了传统2PC中的单点故障问题
2. **懒恢复(Lazy Recovery)**: 事务恢复工作推迟到实际需要时才执行
3. **组提交优化**: 支持将多个事务组合提交以提高性能

### 2.2 事务状态管理

事务状态通过枚举`TransactionState`定义：

```java
public enum TransactionState {
  PREPARED(1),    // 已准备状态
  DELETED(2),     // 已删除状态  
  COMMITTED(3),   // 已提交状态
  ABORTED(4),     // 已中止状态
  UNKNOWN(5);     // 未知状态
}
```

## 3. 事务协调器(Coordinator)机制

### 3.1 协调器职责

协调器(`Coordinator`)负责：

1. **状态管理**: 存储和维护事务的全局状态
2. **冲突检测**: 检测并发事务间的冲突
3. **组提交支持**: 支持将多个事务组合提交

### 3.2 协调器表结构

协调器使用专门的表存储事务状态：

```java
public static final TableMetadata TABLE_METADATA =
    TableMetadata.newBuilder()
        .addColumn(Attribute.ID, DataType.TEXT)           // 事务ID
        .addColumn(Attribute.CHILD_IDS, DataType.TEXT)    // 子事务ID列表(组提交)
        .addColumn(Attribute.STATE, DataType.INT)         // 事务状态
        .addColumn(Attribute.CREATED_AT, DataType.BIGINT) // 创建时间
        .addPartitionKey(Attribute.ID)
        .build();
```

### 3.3 组提交机制

ScalarDB支持组提交优化，通过父子事务ID结构实现：

- **父ID**: 用于标识一组事务
- **子ID**: 标识组内的具体事务
- **延迟处理**: 延迟的事务可以单独提交，不影响组提交

## 4. 两阶段提交(2PC)实现细节

### 4.1 第一阶段：准备阶段(Prepare)

在准备阶段，系统执行以下操作：

1. **创建准备记录**: 为每个修改的记录创建`PREPARED`状态的事务记录
2. **冲突检测**: 检查是否存在并发冲突
3. **版本控制**: 为记录分配新版本号

```java
// 准备阶段的关键代码
putBuilder.textValue(Attribute.ID, id);
putBuilder.intValue(Attribute.STATE, TransactionState.PREPARED.get());
putBuilder.bigIntValue(Attribute.PREPARED_AT, current);
```

### 4.2 第二阶段：提交阶段(Commit)

提交阶段包括：

1. **状态更新**: 将协调器状态更新为`COMMITTED`
2. **记录提交**: 将所有`PREPARED`状态的记录更新为`COMMITTED`
3. **清理工作**: 清理临时数据和元数据

### 4.3 一阶段提交优化

在某些条件下，ScalarDB可以执行一阶段提交：

- 无验证需求(`isolation != SERIALIZABLE`)
- 存在写操作
- 所有变更可以组合为单个操作

## 5. 全局可见性保证机制

### 5.1 可见性控制的核心原理

ScalarDB通过以下机制保证全局可见性：

#### 5.1.1 事务元数据

每个记录都包含事务元数据：

```java
public class TransactionResult {
    public String getId()              // 事务ID
    public TransactionState getState() // 事务状态
    public int getVersion()            // 记录版本
    public long getPreparedAt()        // 准备时间
    public long getCommittedAt()       // 提交时间
}
```

#### 5.1.2 多版本并发控制(MVCC)

ScalarDB使用MVCC机制：

- **版本号**: 每个记录维护版本号，冲突检测时使用
- **时间戳**: 记录准备和提交时间，用于排序和恢复
- **前像数据**: 保存修改前的数据，用于回滚

#### 5.1.3 读取可见性规则

读取操作的可见性规则：

1. **已提交记录**: 状态为`COMMITTED`的记录对所有事务可见
2. **准备记录**: 状态为`PREPARED`的记录仅对创建事务可见
3. **前像数据**: 通过`before_id`和`before_version`访问历史版本

### 5.2 隔离级别支持

ScalarDB支持多种隔离级别：

#### 5.2.1 READ_COMMITTED

- 读取已提交的数据
- 不保证可重复读
- 性能最优

#### 5.2.2 SNAPSHOT

- 基于快照的隔离
- 可能出现读写倾斜和写写倾斜
- 性能与一致性平衡

#### 5.2.3 SERIALIZABLE

- 严格的串行化隔离
- 在线性化操作上实现严格串行化
- 在可串行化操作上实现可串行化
- 需要验证阶段

### 5.3 冲突检测机制

#### 5.3.1 乐观并发控制

ScalarDB采用乐观并发控制：

1. **读取阶段**: 不加锁，记录读取的数据版本
2. **写入阶段**: 检查版本是否发生变化
3. **提交阶段**: 验证无冲突后提交

#### 5.3.2 冲突检测条件

```java
// 检查记录是否被其他事务修改
if (result.isDeemedAsCommitted()) {
    putBuilder.condition(
        ConditionBuilder.putIf(ConditionBuilder.column(ID).isNullText()).build());
} else {
    putBuilder.condition(
        ConditionBuilder.putIf(ConditionBuilder.column(ID).isEqualToText(result.getId()))
            .build());
}
```

## 6. 事务恢复机制

### 6.1 恢复策略

ScalarDB采用懒恢复(Lazy Recovery)策略：

1. **被动恢复**: 只在访问未完成事务时才执行恢复
2. **超时机制**: 超过15秒未提交的事务被视为过期
3. **自动回滚**: 过期事务自动回滚

### 6.2 恢复流程

```java
public void recover(Selection selection, TransactionResult result, 
                   Optional<Coordinator.State> state) {
    if (state.isPresent()) {
        if (state.get().getState().equals(TransactionState.COMMITTED)) {
            rollforwardRecord(selection, result);  // 前滚
        } else {
            rollbackRecord(selection, result);     // 回滚
        }
    } else {
        abortIfExpired(selection, result);         // 过期检查
    }
}
```

### 6.3 恢复类型

- **RETURN_LATEST_RESULT_AND_RECOVER**: 返回最新结果并异步恢复
- **RETURN_COMMITTED_RESULT_AND_RECOVER**: 返回已提交结果并异步恢复

## 7. 性能优化机制

### 7.1 组提交优化

通过组提交减少协调器写入开销：

1. **批量处理**: 多个事务共享一个协调器记录
2. **延迟处理**: 延迟事务单独处理
3. **冲突减少**: 减少协调器表的写入冲突

### 7.2 并行执行

使用`ParallelExecutor`并行处理多个操作：

```java
List<ParallelExecutorTask> tasks = new ArrayList<>(groupedMutations.size());
for (List<Mutation> mutations : groupedMutations) {
    tasks.add(() -> storage.mutate(mutations));
}
parallelExecutor.commitRecords(tasks, context.transactionId);
```

### 7.3 变更分组

`MutationsGrouper`将变更按分区键分组：

- 减少跨分区操作
- 提高批量操作效率
- 降低网络开销

## 8. 全局可见性保证总结

ScalarDB通过以下机制确保全局可见性：

### 8.1 强一致性保证

1. **线性化协调器操作**: 协调器状态更新使用线性化一致性
2. **原子性提交**: 所有记录要么全部提交，要么全部回滚
3. **持久性**: 事务状态持久化存储，故障不丢失

### 8.2 可见性语义

1. **立即可见**: 已提交记录对所有事务立即可见
2. **事务隔离**: 未提交记录对其他事务不可见
3. **版本一致性**: 保证读取到一致的数据版本

### 8.3 故障恢复

1. **状态恢复**: 从协调器状态恢复未完成事务
2. **数据一致性**: 确保恢复后的数据一致性
3. **可用性**: 懒恢复机制确保系统可用性

## 9. 关键设计优势

1. **无单点故障**: 协调器状态分布式存储
2. **高性能**: 组提交和并行执行优化
3. **强一致性**: 基于共识的严格一致性保证
4. **灵活隔离**: 支持多种隔离级别
5. **容错能力**: 完善的恢复机制

## 10. 结论

ScalarDB的分布式事务实现通过共识提交协议，在保证ACID特性的同时，实现了高性能和高可用性。其全局可见性机制通过多版本控制、事务元数据和协调器状态的紧密配合，确保了跨存储系统的强一致性保证。这种设计使其能够在分布式环境中提供可靠的事务处理能力。