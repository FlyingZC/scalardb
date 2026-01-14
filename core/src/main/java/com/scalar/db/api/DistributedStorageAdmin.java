package com.scalar.db.api; // 包声明，定义该接口所属的包

import com.scalar.db.exception.storage.ExecutionException; // 导入执行异常类，用于处理存储操作中的异常情况
import java.util.Collections; // 导入集合工具类，用于创建不可修改的空集合
import java.util.Map; // 导入Map接口，用于存储键值对形式的配置选项
import java.util.Optional; // 导入Optional类，用于包装可能为空的返回值

/**
 * An administrative interface for distributed storage implementations. The user can execute
 * administrative operations with it like createNamespace/createTable/getTableMetadata. // 分布式存储实现的管理接口，用户可以执行管理操作如创建命名空间/创建表/获取表元数据
 *
 * <h3>Usage Examples</h3> // 使用示例标题
 *
 * Here is a simple example to demonstrate how to use it. (Exception handling is omitted for
 * readability.) // 简单示例演示如何使用该接口（为提高可读性省略了异常处理）
 *
 * <pre>{@code // 预格式化代码块开始
 * StorageFactory factory = StorageFactory.create(configFilePath); // 通过配置文件路径创建存储工厂实例
 * DistributedStorageAdmin admin = factory.getAdmin(); // 从工厂获取分布式存储管理器实例
 *
 * // Create a namespace // 创建命名空间
 * // Assumes that the namespace name is NAMESPACE // 假设命名空间名称为NAMESPACE
 * admin.createNamespace(NAMESPACE); // 调用管理器创建指定名称的命名空间
 *
 * // Create a table // 创建表
 * // Assumes that the namespace name and the table name are NAMESPACE and TABLE respectively // 假设命名空间名称和表名称分别为NAMESPACE和TABLE
 * TableMetadata tableMetadata = TableMetadata.newBuilder() // 使用构建器模式创建表元数据对象
 *     ... // 省略其他配置项
 *     .build(); // 构建表元数据对象
 * admin.createTable(NAMESPACE, TABLE, tableMetadata); // 在指定命名空间中创建表并应用元数据
 *
 * // Get a table metadata // 获取表元数据
 * tableMetadata = admin.getTableMetadata(NAMESPACE, TABLE); // 从指定命名空间和表名获取表元数据
 *
 * // Truncate a table // 截断表（清空数据但保留表结构）
 * admin.truncateTable(NAMESPACE, TABLE); // 清空指定命名空间中表的所有数据
 *
 * // Drop a table // 删除表
 * admin.dropTable(NAMESPACE, TABLE); // 删除指定命名空间中的表
 *
 * // Drop a namespace // 删除命名空间
 * admin.dropNamespace(NAMESPACE); // 删除指定名称的命名空间
 * }</pre> // 预格式化代码块结束
 */
public interface DistributedStorageAdmin extends Admin, AutoCloseable { // 分布式存储管理器接口，继承Admin接口和AutoCloseable接口，支持自动关闭资源

  /**
   * Returns the storage information. // 返回存储信息
   *
   * <p>Note: This feature is primarily for internal use. Breaking changes can and will be
   * introduced to it. Users should not depend on it. // 注意：此功能主要用于内部使用，可能会引入破坏性变更，用户不应依赖它
   *
   * @param namespace the namespace to get the storage information for // 要获取存储信息的命名空间
   * @return the storage information // 返回存储信息对象
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   */
  StorageInfo getStorageInfo(String namespace) throws ExecutionException; // 获取指定命名空间的存储信息，操作失败时抛出异常

  /**
   * Creates a virtual table that exposes a logical join of two source tables on their primary key.
   * This feature is intended for scenarios where related data is stored in separate tables but
   * needs to be accessed or queried as a single logical entity. // 创建一个虚拟表，该表展示两个源表在主键上的逻辑连接，此功能适用于相关数据存储在单独表中但需要作为单个逻辑实体访问或查询的场景
   *
   * <p>Semantics: // 语义说明
   *
   * <ul>
   *   <li>The join is performed on the primary-key columns of both sources, which must share the
   *       same schema (columns, order, and types). // 连接在两个源表的主键列上执行，两个源表必须共享相同的模式（列、顺序和类型）
   *   <li>Row set depends on {@code joinType}: // 行集取决于连接类型
   *       <ul>
   *         <li>{@code INNER}: only keys present in both sources. // 内连接：仅包含两个源表中都存在的键
   *         <li>{@code LEFT_OUTER}: all keys from the left; for left-only keys, the right-side
   *             columns appear as {@code NULL}. // 左外连接：包含左表的所有键；对于仅存在于左表的键，右侧列显示为NULL
   *       </ul> // 嵌套无序列表结束
   *   <li>Column order: [primary key columns] + [left non-key columns] + [right non-key columns]. // 列顺序：[主键列] + [左表非键列] + [右表非键列]
   *   <li>No non-key column name conflicts between sources are allowed. // 不允许源表之间存在非键列名冲突
   *   <li>Both sources must reside within the atomicity unit of the underlying storage, meaning
   *       that the atomicity unit must be at least at the namespace level. // 两个源表必须位于底层存储的原子性单元内，这意味着原子性单元必须至少在命名空间级别
   *   <li>Currently, using virtual tables as sources is not supported. // 目前不支持使用虚拟表作为源表
   * </ul> // 无序列表结束
   *
   * <p>Note: This feature is primarily for internal use. Breaking changes can and will be
   * introduced to it. Users should not depend on it. // 注意：此功能主要用于内部使用，可能会引入破坏性变更，用户不应依赖它
   *
   * @param namespace the namespace of the virtual table to create // 要创建的虚拟表所在的命名空间
   * @param table the name of the virtual table to create // 要创建的虚拟表的名称
   * @param leftSourceNamespace the namespace of the left source table // 左源表所在的命名空间
   * @param leftSourceTable the name of the left source table // 左源表的名称
   * @param rightSourceNamespace the namespace of the right source table // 右源表所在的命名空间
   * @param rightSourceTable the name of the right source table // 右源表的名称
   * @param joinType the type of join to perform between the two source tables // 在两个源表之间执行的连接类型
   * @param options additional options for creating the virtual table // 创建虚拟表的附加选项
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   * @throws IllegalArgumentException if preconditions are not met (schema mismatch, name conflicts,
   *     unsupported atomicity unit, etc.) // 如果不满足前置条件（模式不匹配、名称冲突、不支持的原子性单元等）则抛出非法参数异常
   */
  void createVirtualTable( // 创建虚拟表方法，该方法将两个源表在主键上进行逻辑连接
      String namespace, // 虚拟表所在的命名空间参数
      String table, // 虚拟表的名称参数
      String leftSourceNamespace, // 左源表所在的命名空间参数
      String leftSourceTable, // 左源表的名称参数
      String rightSourceNamespace, // 右源表所在的命名空间参数
      String rightSourceTable, // 右源表的名称参数
      VirtualTableJoinType joinType, // 连接类型参数（内连接或左外连接）
      Map<String, String> options) // 附加选项参数（键值对形式）
      throws ExecutionException; // 声明可能抛出执行异常

  /**
   * Creates a virtual table that exposes a logical join of two source tables on their primary key. // 创建一个虚拟表，该表展示两个源表在主键上的逻辑连接
   *
   * <p>See {@link #createVirtualTable(String, String, String, String, String, String,
   * VirtualTableJoinType, Map)} for semantics. // 语义说明请参考createVirtualTable方法的完整版本
   *
   * <p>Note: This feature is primarily for internal use. Breaking changes can and will be
   * introduced to it. Users should not depend on it. // 注意：此功能主要用于内部使用，可能会引入破坏性变更，用户不应依赖它
   *
   * @param namespace the namespace of the virtual table to create // 要创建的虚拟表所在的命名空间
   * @param table the name of the virtual table to create // 要创建的虚拟表的名称
   * @param leftSourceNamespace the namespace of the left source table // 左源表所在的命名空间
   * @param leftSourceTable the name of the left source table // 左源表的名称
   * @param rightSourceNamespace the namespace of the right source table // 右源表所在的命名空间
   * @param rightSourceTable the name of the right source table // 右源表的名称
   * @param joinType the type of join to perform between the two source tables // 在两个源表之间执行的连接类型
   * @param ifNotExists if set to true, the virtual table will be created only if it does not exist
   *     already. If set to false, it will throw an exception if it already exists // 如果设置为true，仅当虚拟表不存在时才创建；如果设置为false，表已存在时将抛出异常
   * @param options additional options for creating the virtual table // 创建虚拟表的附加选项
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   * @throws IllegalArgumentException if preconditions are not met (schema mismatch, name conflicts,
   *     unsupported atomicity unit, etc.) // 如果不满足前置条件（模式不匹配、名称冲突、不支持的原子性单元等）则抛出非法参数异常
   */
  default void createVirtualTable( // 创建虚拟表的默认方法实现，支持ifNotExists参数
      String namespace, // 虚拟表所在的命名空间参数
      String table, // 虚拟表的名称参数
      String leftSourceNamespace, // 左源表所在的命名空间参数
      String leftSourceTable, // 左源表的名称参数
      String rightSourceNamespace, // 右源表所在的命名空间参数
      String rightSourceTable, // 右源表的名称参数
      VirtualTableJoinType joinType, // 连接类型参数（内连接或左外连接）
      boolean ifNotExists, // 是否仅在表不存在时创建的标志参数
      Map<String, String> options) // 附加选项参数（键值对形式）
      throws ExecutionException { // 声明可能抛出执行异常
    if (ifNotExists && tableExists(namespace, table)) { // 如果设置了ifNotExists标志且表已存在
      return; // 则直接返回，不执行创建操作
    } // 结束if条件判断
    createVirtualTable( // 调用完整的createVirtualTable方法执行实际的创建操作
        namespace, // 传递命名空间参数
        table, // 传递表名参数
        leftSourceNamespace, // 传递左源表命名空间参数
        leftSourceTable, // 传递左源表名称参数
        rightSourceNamespace, // 传递右源表命名空间参数
        rightSourceTable, // 传递右源表名称参数
        joinType, // 传递连接类型参数
        options); // 传递附加选项参数
  } // 结束默认方法实现

  /**
   * Creates a virtual table that exposes a logical join of two source tables on their primary key. // 创建一个虚拟表，该表展示两个源表在主键上的逻辑连接
   *
   * <p>See {@link #createVirtualTable(String, String, String, String, String, String,
   * VirtualTableJoinType, Map)} for semantics. // 语义说明请参考createVirtualTable方法的完整版本
   *
   * <p>Note: This feature is primarily for internal use. Breaking changes can and will be
   * introduced to it. Users should not depend on it. // 注意：此功能主要用于内部使用，可能会引入破坏性变更，用户不应依赖它
   *
   * @param namespace the namespace of the virtual table to create // 要创建的虚拟表所在的命名空间
   * @param table the name of the virtual table to create // 要创建的虚拟表的名称
   * @param leftSourceNamespace the namespace of the left source table // 左源表所在的命名空间
   * @param leftSourceTable the name of the left source table // 左源表的名称
   * @param rightSourceNamespace the namespace of the right source table // 右源表所在的命名空间
   * @param rightSourceTable the name of the right source table // 右源表的名称
   * @param joinType the type of join to perform between the two source tables // 在两个源表之间执行的连接类型
   * @param ifNotExists if set to true, the virtual table will be created only if it does not exist
   *     already. If set to false, it will throw an exception if it already exists // 如果设置为true，仅当虚拟表不存在时才创建；如果设置为false，表已存在时将抛出异常
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   * @throws IllegalArgumentException if preconditions are not met (schema mismatch, name conflicts,
   *     unsupported atomicity unit, etc.) // 如果不满足前置条件（模式不匹配、名称冲突、不支持的原子性单元等）则抛出非法参数异常
   */
  default void createVirtualTable( // 创建虚拟表的默认方法实现，支持ifNotExists参数但不指定options
      String namespace, // 虚拟表所在的命名空间参数
      String table, // 虚拟表的名称参数
      String leftSourceNamespace, // 左源表所在的命名空间参数
      String leftSourceTable, // 左源表的名称参数
      String rightSourceNamespace, // 右源表所在的命名空间参数
      String rightSourceTable, // 右源表的名称参数
      VirtualTableJoinType joinType, // 连接类型参数（内连接或左外连接）
      boolean ifNotExists) // 是否仅在表不存在时创建的标志参数
      throws ExecutionException { // 声明可能抛出执行异常
    createVirtualTable( // 调用带options参数的createVirtualTable方法
        namespace, // 传递命名空间参数
        table, // 传递表名参数
        leftSourceNamespace, // 传递左源表命名空间参数
        leftSourceTable, // 传递左源表名称参数
        rightSourceNamespace, // 传递右源表命名空间参数
        rightSourceTable, // 传递右源表名称参数
        joinType, // 传递连接类型参数
        ifNotExists, // 传递ifNotExists标志参数
        Collections.emptyMap()); // 传递空的options参数（使用不可修改的空Map）
  } // 结束默认方法实现

  /**
   * Creates a virtual table that exposes a logical join of two source tables on their primary key. // 创建一个虚拟表，该表展示两个源表在主键上的逻辑连接
   *
   * <p>See {@link #createVirtualTable(String, String, String, String, String, String,
   * VirtualTableJoinType, Map)} for semantics. // 语义说明请参考createVirtualTable方法的完整版本
   *
   * <p>Note: This feature is primarily for internal use. Breaking changes can and will be
   * introduced to it. Users should not depend on it. // 注意：此功能主要用于内部使用，可能会引入破坏性变更，用户不应依赖它
   *
   * @param namespace the namespace of the virtual table to create // 要创建的虚拟表所在的命名空间
   * @param table the name of the virtual table to create // 要创建的虚拟表的名称
   * @param leftSourceNamespace the namespace of the left source table // 左源表所在的命名空间
   * @param leftSourceTable the name of the left source table // 左源表的名称
   * @param rightSourceNamespace the namespace of the right source table // 右源表所在的命名空间
   * @param rightSourceTable the name of the right source table // 右源表的名称
   * @param joinType the type of join to perform between the two source tables // 在两个源表之间执行的连接类型
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   * @throws IllegalArgumentException if preconditions are not met (schema mismatch, name conflicts,
   *     unsupported atomicity unit, etc.) // 如果不满足前置条件（模式不匹配、名称冲突、不支持的原子性单元等）则抛出非法参数异常
   */
  default void createVirtualTable( // 创建虚拟表的默认方法实现，不支持ifNotExists和options参数
      String namespace, // 虚拟表所在的命名空间参数
      String table, // 虚拟表的名称参数
      String leftSourceNamespace, // 左源表所在的命名空间参数
      String leftSourceTable, // 左源表的名称参数
      String rightSourceNamespace, // 右源表所在的命名空间参数
      String rightSourceTable, // 右源表的名称参数
      VirtualTableJoinType joinType) // 连接类型参数（内连接或左外连接）
      throws ExecutionException { // 声明可能抛出执行异常
    createVirtualTable( // 调用带options参数的createVirtualTable方法
        namespace, // 传递命名空间参数
        table, // 传递表名参数
        leftSourceNamespace, // 传递左源表命名空间参数
        leftSourceTable, // 传递左源表名称参数
        rightSourceNamespace, // 传递右源表命名空间参数
        rightSourceTable, // 传递右源表名称参数
        joinType, // 传递连接类型参数
        Collections.emptyMap()); // 传递空的options参数（使用不可修改的空Map）
  } // 结束默认方法实现

  /**
   * Returns the virtual table information. // 返回虚拟表信息
   *
   * <p>Note: This feature is primarily for internal use. Breaking changes can and will be
   * introduced to it. Users should not depend on it. // 注意：此功能主要用于内部使用，可能会引入破坏性变更，用户不应依赖它
   *
   * @param namespace the namespace // 命名空间参数
   * @param table the table // 表名参数
   * @return the virtual table information or {@code Optional.empty()} if the table is not a virtual
   *     table // 返回虚拟表信息，如果表不是虚拟表则返回Optional.empty()
   * @throws ExecutionException if the operation fails // 如果操作失败则抛出执行异常
   * @throws IllegalArgumentException if the table does not exist // 如果表不存在则抛出非法参数异常
   */
  Optional<VirtualTableInfo> getVirtualTableInfo(String namespace, String table) // 获取虚拟表信息方法，返回Optional包装的VirtualTableInfo对象
      throws ExecutionException; // 声明可能抛出执行异常

  /** Closes connections to the storage. */ // 关闭与存储的连接
  @Override // 重写AutoCloseable接口的close方法
  void close(); // 关闭方法声明，用于释放资源
} // 接口定义结束