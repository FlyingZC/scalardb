# ScalarDB元数据管理分析

## 使用代码
```java
// ScalarDB 元数据管理通过TransactionTableMetadataManager实现
TransactionTableMetadataManager tableMetadataManager = 
    new TransactionTableMetadataManager(admin, 300); // 缓存5分钟

// 获取表元数据
TransactionTableMetadata metadata = tableMetadataManager.getTransactionTableMetadata(namespace, table);

// 检查列是否为事务元数据列
boolean isTxColumn = ConsensusCommitUtils.isTransactionMetaColumn(columnName, tableMetadata);

// 检查列是否为前镜像列
boolean isBeforeColumn = metadata.getBeforeImageColumnNames().contains(columnName);

// 检查列是否为后镜像列
boolean isAfterColumn = metadata.getAfterImageColumnNames().contains(columnName);
```

## 总体流程
```km
元数据管理流程
    表元数据获取
        从DistributedStorageAdmin获取原始表元数据
        包装为TransactionTableMetadata增强功能
        使用Caffeine缓存提高性能
        支持缓存过期时间配置

    事务元数据列识别
        识别ScalarDB内部使用的元数据列
        包括:tx_id, tx_state, tx_prepared_at, tx_committed_at, tx_version
        通过前缀(tx_)或属性名匹配
        用于过滤用户可见的数据

    镜像列分类管理
        前镜像列(Before Image): 保存修改前的数据
        后镜像列(After Image): 保存修改后的数据
        动态分类基于表结构
        用于事务回滚和恢复

    主键列管理
        收集分区键和聚类键列名
        用于构建记录的唯一标识
        支持快照的Key结构
        用于冲突检测和验证

    缓存机制
        使用Caffeine LoadingCache
        支持自动加载和过期
        减少存储访问次数
        提高元数据查询性能

    异常处理
        表不存在时返回null
        存储访问异常转换为ExecutionException
        提供详细的错误信息
        保证系统稳定性
```

### 调用链路
```
元数据获取
  TransactionTableMetadataManager.getTransactionTableMetadata()
  ├── TableKey构造
  ├── tableMetadataCache.get()
  │   ├── 缓存命中:直接返回
  │   └── 缓存未命中:admin.getTableMetadata()
  │       ├── 创建TransactionTableMetadata
  │       └── 存入缓存
  └── 返回TransactionTableMetadata

事务元数据检查
  ConsensusCommitUtils.isTransactionMetaColumn()
  ├── 检查Attribute枚举值
  ├── 检查tx_前缀
  └── 返回检查结果

镜像列分类
  TransactionTableMetadata构造函数
  ├── 收集主键列名
  ├── 分类事务元数据列
  ├── 分类前镜像列
  ├── 分类后镜像列
  └── 创建ImmutableLinkedHashSet
```

## 相关类详细解释

### TransactionTableMetadataManager
事务表元数据管理器，提供元数据获取和缓存功能。

```java
@ThreadSafe
public class TransactionTableMetadataManager {
  // 使用Caffeine LoadingCache缓存元数据
  private final LoadingCache<TableKey, TransactionTableMetadata> tableMetadataCache;

  // 构造函数
  public TransactionTableMetadataManager(
      DistributedStorageAdmin admin, long cacheExpirationTimeSecs) {
    
    // 构建缓存配置
    Caffeine<Object, Object> builder = Caffeine.newBuilder();
    if (cacheExpirationTimeSecs >= 0) {
      // 设置缓存过期时间
      builder.expireAfterWrite(cacheExpirationTimeSecs, TimeUnit.SECONDS);
    }
    
    // 构建加载缓存
    tableMetadataCache = builder.build(key -> {
      // 从存储管理员获取表元数据
      TableMetadata tableMetadata = admin.getTableMetadata(key.namespace, key.table);
      if (tableMetadata == null) {
        return null;
      }
      // 包装为TransactionTableMetadata
      return new TransactionTableMetadata(tableMetadata);
    });
  }

  // 根据操作获取表元数据
  @Nullable
  public TransactionTableMetadata getTransactionTableMetadata(Operation operation)
      throws ExecutionException {
    if (!operation.forNamespace().isPresent() || !operation.forTable().isPresent()) {
      throw new IllegalArgumentException(
          CoreError.OPERATION_DOES_NOT_HAVE_TARGET_NAMESPACE_OR_TABLE_NAME.buildMessage(operation));
    }
    return getTransactionTableMetadata(operation.forNamespace().get(), operation.forTable().get());
  }

  // 根据命名空间和表名获取表元数据
  @Nullable
  public TransactionTableMetadata getTransactionTableMetadata(String namespace, String table)
      throws ExecutionException {
    try {
      TableKey key = new TableKey(namespace, table);
      return tableMetadataCache.get(key);
    } catch (CompletionException e) {
      throw new ExecutionException(
          CoreError.GETTING_TABLE_METADATA_FAILED.buildMessage(
              ScalarDbUtils.getFullTableName(namespace, table)),
          e.getCause());
    }
  }

  // 表键类，用作缓存的键
  private static class TableKey {
    public final String namespace;
    public final String table;

    public TableKey(String namespace, String table) {
      this.namespace = namespace;
      this.table = table;
    }

    @Override
    public boolean equals(Object o) {
      if (this == o) {
        return true;
      }
      if (!(o instanceof TableKey)) {
        return false;
      }
      TableKey tableKey = (TableKey) o;
      return namespace.equals(tableKey.namespace) && table.equals(tableKey.table);
    }

    @Override
    public int hashCode() {
      return Objects.hash(namespace, table);
    }
  }
}
```

### TransactionTableMetadata
事务表元数据类，增强原始表元数据功能。

```java
@Immutable
public class TransactionTableMetadata {
  private final TableMetadata tableMetadata;
  private final ImmutableLinkedHashSet<String> primaryKeyColumnNames;
  private final ImmutableLinkedHashSet<String> transactionMetaColumnNames;
  private final ImmutableLinkedHashSet<String> beforeImageColumnNames;
  private final ImmutableLinkedHashSet<String> afterImageColumnNames;

  // 构造函数
  public TransactionTableMetadata(TableMetadata tableMetadata) {
    this.tableMetadata = tableMetadata;
    
    // 收集主键列名
    primaryKeyColumnNames = new ImmutableLinkedHashSet<>(
        Streams.concat(
                tableMetadata.getPartitionKeyNames().stream(),
                tableMetadata.getClusteringKeyNames().stream())
            .collect(Collectors.toCollection(LinkedHashSet::new)));
    
    // 分类事务元数据列
    transactionMetaColumnNames = new ImmutableLinkedHashSet<>(
        tableMetadata.getColumnNames().stream()
            .filter(c -> ConsensusCommitUtils.isTransactionMetaColumn(c, tableMetadata))
            .collect(Collectors.toList()));
    
    // 分类前镜像列
    beforeImageColumnNames = new ImmutableLinkedHashSet<>(
        tableMetadata.getColumnNames().stream()
            .filter(c -> ConsensusCommitUtils.isBeforeImageColumn(c, tableMetadata))
            .collect(Collectors.toList()));
    
    // 分类后镜像列
    afterImageColumnNames = new ImmutableLinkedHashSet<>(
        tableMetadata.getColumnNames().stream()
            .filter(c -> ConsensusCommitUtils.isAfterImageColumn(c, tableMetadata))
            .collect(Collectors.toList()));
  }

  // 获取表元数据
  public TableMetadata getTableMetadata() {
    return tableMetadata;
  }

  // 获取所有列名
  public LinkedHashSet<String> getColumnNames() {
    return tableMetadata.getColumnNames();
  }

  // 获取列数据类型
  public DataType getColumnDataType(String columnName) {
    return tableMetadata.getColumnDataType(columnName);
  }

  // 获取分区键名
  public LinkedHashSet<String> getPartitionKeyNames() {
    return tableMetadata.getPartitionKeyNames();
  }

  // 获取聚类键名
  public LinkedHashSet<String> getClusteringKeyNames() {
    return tableMetadata.getClusteringKeyNames();
  }

  // 获取聚类顺序
  public Scan.Ordering.Order getClusteringOrder(String clusteringKeyName) {
    return tableMetadata.getClusteringOrder(clusteringKeyName);
  }

  // 获取所有聚类顺序
  public Map<String, Order> getClusteringOrders() {
    return tableMetadata.getClusteringOrders();
  }

  // 获取二级索引名
  public Set<String> getSecondaryIndexNames() {
    return tableMetadata.getSecondaryIndexNames();
  }

  // 获取主键列名
  public LinkedHashSet<String> getPrimaryKeyColumnNames() {
    return primaryKeyColumnNames;
  }

  // 获取事务元数据列名
  public LinkedHashSet<String> getTransactionMetaColumnNames() {
    return transactionMetaColumnNames;
  }

  // 获取前镜像列名
  public LinkedHashSet<String> getBeforeImageColumnNames() {
    return beforeImageColumnNames;
  }

  // 获取后镜像列名
  public LinkedHashSet<String> getAfterImageColumnNames() {
    return afterImageColumnNames;
  }
}
```

### ConsensusCommitUtils中的元数据工具方法
提供元数据相关的工具方法。

```java
public class ConsensusCommitUtils {
  // 检查列是否为事务元数据列
  public static boolean isTransactionMetaColumn(String columnName, TableMetadata metadata) {
    // 检查是否为Attribute枚举中定义的列
    for (Attribute attribute : Attribute.values()) {
      if (attribute.getColumnName().equals(columnName)) {
        return true;
      }
    }
    
    // 检查是否有tx_前缀
    if (columnName.startsWith(Attribute.TRANSACTION_PREFIX)) {
      return true;
    }
    
    return false;
  }

  // 检查列是否为前镜像列
  public static boolean isBeforeImageColumn(String columnName, TableMetadata metadata) {
    return columnName.startsWith(Attribute.BEFORE_PREFIX) 
        && metadata.getColumnNames().contains(columnName);
  }

  // 检查列是否为后镜像列
  public static boolean isAfterImageColumn(String columnName, TableMetadata metadata) {
    return !isTransactionMetaColumn(columnName, metadata) 
        && !isBeforeImageColumn(columnName, metadata)
        && metadata.getColumnNames().contains(columnName);
  }

  // 从前镜像创建后镜像列
  public static void createAfterImageColumnsFromBeforeImage(
      Map<String, Column<?>> columns, 
      TransactionResult result, 
      Set<String> beforeImageColumnNames) {
    for (String beforeImageColumnName : beforeImageColumnNames) {
      String afterImageColumnName = beforeImageColumnName.substring(Attribute.BEFORE_PREFIX.length());
      Column<?> beforeImageColumn = result.getColumns().get(beforeImageColumnName);
      if (beforeImageColumn != null) {
        columns.put(afterImageColumnName, beforeImageColumn);
      }
    }
  }

  // 获取事务表元数据
  public static TransactionTableMetadata getTransactionTableMetadata(
      TransactionTableMetadataManager tableMetadataManager, Operation operation)
      throws ExecutionException {
    assert operation.forNamespace().isPresent() && operation.forTable().isPresent();

    return tableMetadataManager.getTransactionTableMetadata(
        operation.forNamespace().get(), operation.forTable().get());
  }
}
```

### Attribute枚举
定义事务相关的属性名。

```java
public enum Attribute {
  ID("tx_id"),
  STATE("tx_state"),
  PREPARED_AT("tx_prepared_at"),
  COMMITTED_AT("tx_committed_at"),
  VERSION("tx_version"),
  CHILD_IDS("tx_child_ids"),
  CREATED_AT("tx_created_at");

  private final String columnName;

  Attribute(String columnName) {
    this.columnName = columnName;
  }

  public String getColumnName() {
    return columnName;
  }

  public static final String TRANSACTION_PREFIX = "tx_";
  public static final String BEFORE_PREFIX = "before_";
}
```

## 关键机制分析

### 1. 元数据缓存机制
- **Caffeine缓存**: 使用高性能的Caffeine LoadingCache
- **自动加载**: 缓存未命中时自动从存储加载
- **过期策略**: 支持基于时间的过期策略
- **线程安全**: 缓存操作是线程安全的

### 2. 事务元数据识别
- **Attribute枚举**: 定义标准的事务元数据列
- **前缀匹配**: 识别tx_前缀的列
- **动态检查**: 运行时检查列类型
- **过滤功能**: 用于过滤用户不可见的列

### 3. 镜像列管理
- **前镜像列**: 保存before_前缀的列
- **后镜像列**: 非事务元数据和非前镜像列
- **动态分类**: 根据表结构动态分类
- **恢复支持**: 支持事务回滚和恢复

### 4. 主键管理
- **分区键和聚类键**: 收集所有主键列
- **唯一标识**: 用于构建记录的唯一标识
- **快照Key**: 支持快照的Key结构
- **冲突检测**: 用于并发控制

### 5. 性能优化
- **缓存命中**: 减少存储访问次数
- **批量操作**: 支持批量元数据获取
- **延迟加载**: 按需加载元数据
- **内存效率**: 使用不可变集合减少内存占用

### 6. 异常处理
- **表不存在**: 返回null而非异常
- **存储异常**: 转换为ExecutionException
- **参数验证**: 验证操作参数的有效性
- **错误信息**: 提供详细的错误信息

### 7. 扩展性设计
- **包装模式**: 增强原始TableMetadata功能
- **工具方法**: 提供便捷的工具方法
- **配置灵活**: 支持缓存时间配置
- **接口一致**: 保持与原始接口的一致性

### 8. 一致性保证
- **不可变对象**: 元数据对象不可变
- **线程安全**: 所有操作都是线程安全的
- **原子操作**: 缓存操作是原子的
- **数据一致性**: 保证缓存与存储的一致性

## 总结

ScalarDB的元数据管理机制通过TransactionTableMetadataManager提供了高效的元数据获取和管理功能。缓存机制显著提高了性能，镜像列分类支持事务的回滚和恢复，事务元数据识别实现了用户数据的透明性。整个设计既保证了功能的完整性，又通过缓存和优化技术提高了性能，是分布式事务系统元数据管理的优秀实现。