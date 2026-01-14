package com.scalar.db.dataloader.core.dataimport.task;

import com.scalar.db.api.DistributedTransactionManager;
import com.scalar.db.api.Result;
import com.scalar.db.dataloader.core.dataimport.dao.ScalarDbDaoException;
import com.scalar.db.io.Column;
import com.scalar.db.io.Key;
import java.util.List;
import java.util.Optional;

/**
 * An import task that performs data operations using a {@link DistributedTransactionManager}.
 *
 * <p>This class extends {@link ImportTask} and provides concrete implementations for retrieving and
 * storing records using a {@link DistributedTransactionManager} instance. It serves as a bridge
 * between the import process and the underlying transactional data management layer in ScalarDB.
 *
 * <p>The task supports both read and write operations:
 *
 * <ul>
 *   <li>Retrieving existing records using partition and optional clustering keys.
 *   <li>Inserting or updating records with their associated column values.
 * </ul>
 *
 * <p>All data operations are delegated to the DAO configured within {@link ImportTaskParams},
 * executed through the provided {@link DistributedTransactionManager}. The manager must be properly
 * initialized and connected before creating an instance of this class.
 */
public class ImportStorageTask extends ImportTask { // 导入存储任务类，继承自ImportTask，使用分布式事务管理器执行数据导入操作，是导入流程与底层事务数据管理层之间的桥梁

  private final DistributedTransactionManager manager; // 分布式事务管理器实例，用于执行事务性数据操作，在构造函数中初始化后不可变

  /**
   * Constructs an {@code ImportStorageTask} with the specified parameters and transaction manager.
   *
   * @param params the import task parameters containing configuration and DAO objects
   * @param manager the {@link DistributedTransactionManager} instance used for transactional data
   *     operations
   * @throws NullPointerException if either {@code params} or {@code manager} is {@code null}
   */
  public ImportStorageTask(ImportTaskParams params, DistributedTransactionManager manager) { // 构造函数，初始化导入存储任务，接收导入任务参数和分布式事务管理器实例
    super(params); // 调用父类ImportTask的构造函数，传递导入任务参数以初始化基类配置
    this.manager = manager; // 将传入的分布式事务管理器实例赋值给成员变量，用于后续的数据操作
  }

  /**
   * Retrieves a data record from the database using the specified keys.
   *
   * <p>This method attempts to fetch a single record from the given table using the provided
   * partition and optional clustering keys. The retrieval is executed through the DAO configured in
   * {@link ImportTaskParams}, utilizing the associated {@link DistributedTransactionManager}.
   *
   * @param namespace the ScalarDB namespace of the target table
   * @param tableName the name of the target table
   * @param partitionKey the partition key identifying the record's partition
   * @param clusteringKey the clustering key for uniquely identifying the record within the
   *     partition
   * @return an {@link Optional} containing the {@link Result} if a record exists, or an empty
   *     {@link Optional} if no matching record is found
   * @throws ScalarDbDaoException if an error occurs during the retrieval operation, such as a
   *     connection failure or invalid table/namespace
   */
  @Override
  protected Optional<Result> getDataRecord( // 获取数据记录方法，使用分区键和可选的聚类键从数据库中查询单条记录，通过配置的DAO和分布式事务管理器执行
      String namespace, String tableName, Key partitionKey, Key clusteringKey) // 参数：命名空间、表名、分区键、聚类键，用于定位目标记录
      throws ScalarDbDaoException { // 声明可能抛出DAO异常，如连接失败或表/命名空间无效
    return params.getDao().get(namespace, tableName, partitionKey, clusteringKey, this.manager); // 调用DAO的get方法，使用指定的键和事务管理器查询记录，返回包含结果的Optional对象
  }

  /**
   * Saves or updates a record in the database using the specified keys and column values.
   *
   * <p>This method writes or updates a record in the specified table using the provided keys and
   * columns. The operation is performed through the DAO configured in {@link ImportTaskParams},
   * utilizing the associated {@link DistributedTransactionManager}.
   *
   * @param namespace the ScalarDB namespace of the target table
   * @param tableName the name of the target table
   * @param partitionKey the partition key determining where the record will be stored
   * @param clusteringKey the clustering key for uniquely identifying the record within the
   *     partition
   * @param columns the list of columns containing the data to be stored
   * @throws ScalarDbDaoException if an error occurs during the save operation, such as connection
   *     issues, invalid data types, or constraint violations
   */
  @Override
  protected void saveRecord( // 保存记录方法，使用指定的键和列值向数据库写入或更新记录，通过配置的DAO和分布式事务管理器执行
      String namespace,
      String tableName,
      Key partitionKey,
      Key clusteringKey,
      List<Column<?>> columns) // 参数：命名空间、表名、分区键、聚类键、列值列表，用于确定记录位置和存储数据
      throws ScalarDbDaoException { // 声明可能抛出DAO异常，如连接问题、数据类型无效或约束违反
    params.getDao().put(namespace, tableName, partitionKey, clusteringKey, columns, this.manager); // 调用DAO的put方法，使用指定的键、列值和事务管理器执行插入或更新操作
  }
}
