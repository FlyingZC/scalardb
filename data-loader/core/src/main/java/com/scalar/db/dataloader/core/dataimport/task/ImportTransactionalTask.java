package com.scalar.db.dataloader.core.dataimport.task; // 定义包路径，该类属于数据导入任务的子包

import com.scalar.db.api.DistributedTransaction; // 导入分布式事务接口，用于在事务上下文中执行操作
import com.scalar.db.api.Result; // 导入结果接口，表示数据库查询返回的结果
import com.scalar.db.dataloader.core.dataimport.dao.ScalarDbDaoException; // 导入DAO异常类，处理数据访问过程中的错误
import com.scalar.db.io.Column; // 导入列类，表示数据库表中的列及其值
import com.scalar.db.io.Key; // 导入键类，表示数据库的主键（分区键或聚类键）
import java.util.List; // 导入列表接口，用于存储列集合
import java.util.Optional; // 导入Optional类，用于可能为空的返回值

/**
 * An import task that operates within a {@link DistributedTransaction} context. // 在分布式事务上下文中运行的导入任务
 *
 * <p>This class extends {@link ImportTask} and provides transactional semantics for data import // 该类继承自ImportTask，为数据导入操作提供事务语义
 * operations. It ensures that all data operations (get and put) are executed within the same // 确保所有数据操作（get和put）在同一事务上下文中执行
 * transaction context, maintaining ACID properties. // 保持ACID属性（原子性、一致性、隔离性、持久性）
 *
 * <p>The task uses a single {@link DistributedTransaction} instance throughout its lifecycle, which // 该任务在整个生命周期中使用单个DistributedTransaction实例
 * is passed during construction. This transaction must be managed (committed or aborted) by the // 该事务在构造时传入，必须由调用者管理（提交或中止）
 * caller. // 调用者负责事务的生命周期管理
 */
public class ImportTransactionalTask extends ImportTask { // 定义事务性导入任务类，继承自基础导入任务

  private final DistributedTransaction transaction; // 成员变量：存储分布式事务实例，用于执行所有数据操作

  /**
   * Constructs an {@code ImportTransactionalTask} with the specified parameters and transaction. // 构造函数，使用指定参数和事务创建实例
   *
   * @param params the import task parameters containing configuration and DAO objects // 导入任务参数，包含配置信息和DAO对象
   * @param transaction the distributed transaction to be used for all data operations. This // 用于所有数据操作的分布式事务
   *     transaction should be properly managed (committed/aborted) by the caller // 该事务应由调用者正确管理（提交或中止）
   */
  public ImportTransactionalTask(ImportTaskParams params, DistributedTransaction transaction) { // 构造函数，接收任务参数和事务对象
    super(params); // 调用父类ImportTask的构造函数，初始化基础配置
    this.transaction = transaction; // 将传入的事务对象保存到成员变量中
  }

  /**
   * Retrieves a data record within the active transaction context. // 在活动事务上下文中检索数据记录
   *
   * <p>This method overrides the base implementation to ensure the get operation is executed within // 该方法重写基类实现，确保get操作在事务上下文中执行
   * the transaction context provided during construction. // 使用构造时提供的事务上下文
   *
   * @param namespace the namespace of the table to query // 要查询的表的命名空间
   * @param tableName the name of the table to query // 要查询的表的名称
   * @param partitionKey the partition key identifying the record's partition // 分区键，标识记录所在的分区
   * @param clusteringKey the clustering key for further record identification within the partition // 聚类键，用于在分区内进一步标识记录
   * @return an {@link Optional} containing the {@link Result} if the record exists, otherwise an // 返回包含Result的Optional（如果记录存在），否则返回空Optional
   *     empty {@link Optional} // 空的Optional对象
   * @throws ScalarDbDaoException if an error occurs during the database operation or if the // 如果数据库操作期间发生错误或事务遇到问题则抛出异常
   *     transaction encounters any issues // 事务相关的问题也会触发此异常
   */
  @Override // 标注该方法重写父类方法
  protected Optional<Result> getDataRecord( // 受保护方法，在事务上下文中获取数据记录
      String namespace, String tableName, Key partitionKey, Key clusteringKey) // 方法参数：命名空间、表名、分区键、聚类键
      throws ScalarDbDaoException { // 声明可能抛出DAO异常
    return params.getDao().get(namespace, tableName, partitionKey, clusteringKey, transaction); // 调用DAO的get方法，传入事务对象执行查询
  }

  /**
   * Saves a record within the active transaction context. // 在活动事务上下文中保存记录
   *
   * <p>This method overrides the base implementation to ensure the put operation is executed within // 该方法重写基类实现，确保put操作在事务上下文中执行
   * the transaction context provided during construction. // 使用构造时提供的事务上下文
   *
   * @param namespace the namespace of the target table // 目标表的命名空间
   * @param tableName the name of the target table // 目标表的名称
   * @param partitionKey the partition key determining where the record will be stored // 分区键，决定记录存储的位置
   * @param clusteringKey the clustering key for ordering/organizing records within the partition // 聚类键，用于在分区内排序/组织记录
   * @param columns the list of columns containing the actual data to be saved // 包含要保存的实际数据的列列表
   * @throws ScalarDbDaoException if an error occurs during the database operation or if the // 如果数据库操作期间发生错误或事务遇到问题则抛出异常
   *     transaction encounters any issues // 事务相关的问题也会触发此异常
   */
  @Override // 标注该方法重写父类方法
  protected void saveRecord( // 受保护方法，在事务上下文中保存记录
      String namespace, // 参数：命名空间
      String tableName, // 参数：表名
      Key partitionKey, // 参数：分区键
      Key clusteringKey, // 参数：聚类键
      List<Column<?>> columns) // 参数：列列表，包含要保存的数据
      throws ScalarDbDaoException { // 声明可能抛出DAO异常
    params.getDao().put(namespace, tableName, partitionKey, clusteringKey, columns, transaction); // 调用DAO的put方法，传入事务对象执行插入/更新
  } // 方法结束
} // 类定义结束