package com.scalar.db.dataloader.core.dataimport.dao;

import com.scalar.db.api.DistributedTransaction;
import com.scalar.db.api.DistributedTransactionManager;
import com.scalar.db.api.Get;
import com.scalar.db.api.GetBuilder;
import com.scalar.db.api.Put;
import com.scalar.db.api.PutBuilder.Buildable;
import com.scalar.db.api.Result;
import com.scalar.db.api.Scan;
import com.scalar.db.api.ScanBuilder;
import com.scalar.db.api.TransactionManagerCrudOperable;
import com.scalar.db.dataloader.core.DataLoaderError;
import com.scalar.db.dataloader.core.ScanRange;
import com.scalar.db.exception.transaction.CrudException;
import com.scalar.db.exception.transaction.UnknownTransactionStatusException;
import com.scalar.db.io.Column;
import com.scalar.db.io.Key;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import javax.annotation.Nullable;

/** The generic DAO that is used to scan ScalarDB data */ // 通用的数据访问对象类，用于在ScalarDB中扫描数据，提供对数据的增删改查操作
public class ScalarDbDao { // 数据访问对象类，封装了ScalarDB的底层操作，为上层提供统一的数据访问接口

  /**
   * Retrieves a record from a ScalarDB table using the specified partition and optional clustering
   * keys while operating in storage mode through a {@link DistributedTransactionManager}.
   *
   * <p>This method creates a {@link Get} operation for the given namespace and table, executes it
   * using the provided transaction manager, and returns the result if the record exists.
   *
   * @param namespace the name of the ScalarDB namespace containing the target table
   * @param table the name of the table to retrieve the record from
   * @param partitionKey the partition key identifying the record's partition
   * @param clusteringKey the optional clustering key identifying a specific record within the
   *     partition; may be {@code null} if the table does not use clustering keys
   * @param manager the {@link DistributedTransactionManager} instance used to perform the get
   *     operation
   * @return an {@link Optional} containing the {@link Result} if the record exists, or an empty
   *     {@link Optional} if not found
   * @throws ScalarDbDaoException if an error occurs while performing the get operation or
   *     interacting with ScalarDB
   */
  public Optional<Result> get( // 使用存储模式从ScalarDB表中获取记录，根据分区键和可选的聚类键查询单条记录
      String namespace, // ScalarDB命名空间名称，用于标识数据库的逻辑分组
      String table, // 表名称，指定要查询的表
      Key partitionKey, // 分区键，用于定位记录所在的分区，是ScalarDB数据分片的基础
      Key clusteringKey, // 聚类键，用于在分区内精确定位记录，可以为空
      DistributedTransactionManager manager) // 分布式事务管理器，用于执行存储模式下的操作
      throws ScalarDbDaoException { // 声明可能抛出数据访问异常

    // Retrieving the key data for logging
    String loggingKey = keysToString(partitionKey, clusteringKey); // 将分区键和聚类键转换为字符串，用于日志记录和错误信息输出

    try { // 开始异常捕获，处理可能的数据库操作异常
      Get get = createGetWith(namespace, table, partitionKey, clusteringKey); // 创建Get操作对象，设置命名空间、表名、分区键和聚类键
      return manager.get(get); // 通过事务管理器执行Get操作，返回包含结果的Optional对象，如果记录不存在则返回空Optional
    } catch (CrudException | UnknownTransactionStatusException e) { // 捕获CRUD操作异常和未知事务状态异常
      throw new ScalarDbDaoException("error GET " + loggingKey, e); // 将底层异常包装为自定义的DAO异常，并附加键信息以便调试
    } // 结束异常捕获
  } // 结束get方法

  /**
   * Retrieve record from ScalarDB instance in transaction mode
   *
   * @param namespace Namespace name
   * @param table Table name
   * @param partitionKey Partition key
   * @param clusteringKey Optional clustering key for get
   * @param transaction ScalarDB transaction instance
   * @return Optional get result
   * @throws ScalarDbDaoException if something goes wrong while reading the data
   */
  public Optional<Result> get( // 使用事务模式从ScalarDB实例中检索记录
      String namespace, // 命名空间名称
      String table, // 表名称
      Key partitionKey, // 分区键
      Key clusteringKey, // 可选的聚类键，用于精确查询
      DistributedTransaction transaction) // ScalarDB事务实例，用于在事务上下文中执行操作
      throws ScalarDbDaoException { // 声明可能抛出数据访问异常

    Get get = createGetWith(namespace, table, partitionKey, clusteringKey); // 创建Get操作对象
    // Retrieving the key data for logging
    String loggingKey = keysToString(partitionKey, clusteringKey); // 获取键的字符串表示用于日志
    try { // 开始异常捕获
      return transaction.get(get); // 在事务中执行Get操作，返回查询结果
    } catch (CrudException e) { // 捕获CRUD操作异常
      throw new ScalarDbDaoException("error GET " + loggingKey, e.getCause()); // 包装异常并抛出，获取根本原因
    } // 结束异常捕获
  } // 结束get方法

  /**
   * Save record in ScalarDB instance
   *
   * @param namespace Namespace name
   * @param table Table name
   * @param partitionKey Partition key
   * @param clusteringKey Optional clustering key
   * @param columns List of column values to be inserted or updated
   * @param transaction ScalarDB transaction instance
   * @throws ScalarDbDaoException if something goes wrong while executing the transaction
   */
  public void put( // 在ScalarDB实例中保存记录，支持插入新记录或更新现有记录
      String namespace, // 命名空间名称
      String table, // 表名称
      Key partitionKey, // 分区键
      Key clusteringKey, // 可选的聚类键
      List<Column<?>> columns, // 要插入或更新的列值列表
      DistributedTransaction transaction) // ScalarDB事务实例
      throws ScalarDbDaoException { // 声明可能抛出数据访问异常

    Put put = createPutWith(namespace, table, partitionKey, clusteringKey, columns); // 创建Put操作对象
    try { // 开始异常捕获
      transaction.put(put); // 在事务中执行Put操作，将数据写入数据库
    } catch (CrudException e) { // 捕获CRUD操作异常
      throw new ScalarDbDaoException( // 包装异常并抛出
          DataLoaderError.ERROR_CRUD_EXCEPTION.buildMessage(e.getMessage()), e); // 构建错误消息并传递原始异常
    } // 结束异常捕获
  } // 结束put方法

  /**
   * Saves a record into a ScalarDB table using the specified partition and optional clustering keys
   * through a {@link DistributedTransactionManager}.
   *
   * <p>This method constructs a {@link Put} operation with the provided key and column information,
   * then executes it using the given transaction manager. The operation inserts a new record or
   * updates an existing one if a record with the same primary key already exists.
   *
   * @param namespace the name of the ScalarDB namespace containing the target table
   * @param table the name of the table where the record will be inserted or updated
   * @param partitionKey the partition key identifying the record's partition
   * @param clusteringKey the optional clustering key identifying a specific record within the
   *     partition; may be {@code null} if the table does not use clustering keys
   * @param columns the list of {@link Column} objects representing the column values to insert or
   *     update
   * @param manager the {@link DistributedTransactionManager} instance used to perform the put
   *     operation
   * @throws ScalarDbDaoException if an error occurs while executing the put operation or
   *     interacting with ScalarDB
   */
  public void put( // 通过分布式事务管理器将记录保存到ScalarDB表
      String namespace, // 命名空间名称
      String table, // 表名称
      Key partitionKey, // 分区键
      Key clusteringKey, // 可选的聚类键
      List<Column<?>> columns, // 列值列表
      DistributedTransactionManager manager) // 分布式事务管理器
      throws ScalarDbDaoException { // 声明可能抛出数据访问异常
    Put put = createPutWith(namespace, table, partitionKey, clusteringKey, columns); // 创建Put操作对象
    try { // 开始异常捕获
      manager.put(put); // 通过事务管理器执行Put操作
    } catch (CrudException | UnknownTransactionStatusException e) { // 捕获CRUD异常和未知事务状态异常
      throw new ScalarDbDaoException( // 包装异常并抛出
          DataLoaderError.ERROR_CRUD_EXCEPTION.buildMessage(e.getMessage()), e); // 构建错误消息
    } // 结束异常捕获
  } // 结束put方法

  /**
   * Scan a ScalarDB table
   *
   * @param namespace ScalarDB namespace
   * @param table ScalarDB table name
   * @param partitionKey Partition key used in ScalarDB scan
   * @param range Optional range to set ScalarDB scan start and end values
   * @param sorts Optional scan clustering key sorting values
   * @param projections List of column projection to use during scan
   * @param limit Scan limit value
   * @param transaction Distributed Transaction manager for ScalarDB connection that is * running in
   *     transaction mode
   * @return List of ScalarDB scan results
   * @throws ScalarDbDaoException if scan fails
   */
  public List<Result> scan( // 扫描ScalarDB表，根据指定条件查询多条记录
      String namespace, // ScalarDB命名空间
      String table, // 表名称
      Key partitionKey, // 扫描使用的分区键
      ScanRange range, // 可选的扫描范围，设置扫描的起始和结束值
      List<Scan.Ordering> sorts, // 可选的聚类键排序配置
      List<String> projections, // 列投影列表，指定要返回的列
      int limit, // 扫描结果数量限制
      DistributedTransaction transaction) // 事务模式下的分布式事务实例
      throws ScalarDbDaoException { // 声明可能抛出数据访问异常

    // Create scan
    Scan scan = createScan(namespace, table, partitionKey, range, sorts, projections, limit); // 创建Scan操作对象

    // scan data
    try { // 开始异常捕获
      return transaction.scan(scan); // 在事务中执行扫描操作，返回结果列表
    } catch (CrudException | NoSuchElementException e) { // 捕获CRUD异常和无元素异常
      // No such element Exception is thrown when the scan is done in transaction mode but
      // ScalarDB is running in storage mode
      throw new ScalarDbDaoException(DataLoaderError.ERROR_SCAN.buildMessage(e.getMessage()), e); // 包装异常并抛出，处理事务模式和存储模式不匹配的情况
    } // 结束异常捕获
  } // 结束scan方法

  /**
   * Creates a {@link TransactionManagerCrudOperable.Scanner} instance for reading data from
   * ScalarDB.
   *
   * <p>a scanner that iterates over the retrieved records. It performs the scan transactionally
   * using a {@link DistributedTransactionManager}.
   *
   * @param namespace the ScalarDB namespace to scan
   * @param table the ScalarDB table name
   * @param projectionColumns the list of column names to include in the scan results
   * @param limit the maximum number of records to retrieve
   * @param manager the {@link DistributedTransactionManager} used to obtain the ScalarDB scanner in
   *     storage mode
   * @return a {@link TransactionManagerCrudOperable.Scanner} instance for iterating over the scan
   *     results
   * @throws ScalarDbDaoException if an error occurs while creating or executing the scan
   */
  public TransactionManagerCrudOperable.Scanner createScanner( // 创建扫描器实例，用于流式读取ScalarDB数据
      String namespace, // 要扫描的命名空间
      String table, // 表名称
      List<String> projectionColumns, // 列投影列表
      int limit, // 结果数量限制
      DistributedTransactionManager manager) // 存储模式下的分布式事务管理器
      throws ScalarDbDaoException { // 声明可能抛出数据访问异常
    Scan scan = // 创建Scan操作对象
        createScan(namespace, table, null, null, new ArrayList<>(), projectionColumns, limit); // 调用createScan方法，不指定分区键、范围和排序
    try { // 开始异常捕获
      return manager.getScanner(scan); // 通过事务管理器获取扫描器，用于迭代读取结果
    } catch (CrudException e) { // 捕获CRUD异常
      throw new ScalarDbDaoException(DataLoaderError.ERROR_SCAN.buildMessage(e.getMessage()), e); // 包装异常并抛出
    } // 结束异常捕获
  } // 结束createScanner方法

  /**
   * Creates a {@link TransactionManagerCrudOperable.Scanner} instance for reading data from
   * ScalarDB.
   *
   * <p>returns a scanner that iterates over the matching records. The scan is performed
   * transactionally through a {@link DistributedTransactionManager}.
   *
   * @param namespace the ScalarDB namespace to scan
   * @param table the ScalarDB table name
   * @param partitionKey the optional {@link Key} representing the partition key for the scan
   * @param scanRange the optional {@link ScanRange} defining the start and end boundaries for the
   *     scan
   * @param sortOrders the optional list of {@link Scan.Ordering} objects defining the clustering
   *     key sort order
   * @param projectionColumns the optional list of column names to include in the scan results
   * @param limit the maximum number of records to retrieve
   * @param manager the {@link DistributedTransactionManager} used to obtain the ScalarDB scanner in
   *     storage mode
   * @return a {@link TransactionManagerCrudOperable.Scanner} instance for iterating over scan
   *     results
   * @throws ScalarDbDaoException if an error occurs while creating or executing the scan
   */
  public TransactionManagerCrudOperable.Scanner createScanner( // 创建扫描器实例的完整版本，支持所有扫描参数
      String namespace, // 命名空间
      String table, // 表名称
      @Nullable Key partitionKey, // 可选的分区键
      @Nullable ScanRange scanRange, // 可选的扫描范围
      @Nullable List<Scan.Ordering> sortOrders, // 可选的排序配置
      @Nullable List<String> projectionColumns, // 可选的列投影列表
      int limit, // 结果数量限制
      DistributedTransactionManager manager) // 分布式事务管理器
      throws ScalarDbDaoException { // 声明可能抛出数据访问异常
    Scan scan = // 创建Scan操作对象
        createScan(namespace, table, partitionKey, scanRange, sortOrders, projectionColumns, limit); // 调用createScan方法，传入所有参数
    try { // 开始异常捕获
      return manager.getScanner(scan); // 通过事务管理器获取扫描器
    } catch (CrudException e) { // 捕获CRUD异常
      throw new ScalarDbDaoException(DataLoaderError.ERROR_SCAN.buildMessage(e.getMessage()), e); // 包装异常并抛出
    } // 结束异常捕获
  } // 结束createScanner方法

  /**
   * Create ScalarDB scan instance
   *
   * @param namespace ScalarDB namespace
   * @param table ScalarDB table name
   * @param partitionKey Partition key used in ScalarDB scan
   * @param scanRange Optional range to set ScalarDB scan start and end values
   * @param sortOrders Optional scan clustering key sorting values
   * @param projectionColumns List of column projection to use during scan
   * @param limit Scan limit value
   * @return ScalarDB scan instance
   */
  Scan createScan( // 创建ScalarDB扫描实例的内部方法，根据参数构建Scan对象
      String namespace, // 命名空间
      String table, // 表名称
      @Nullable Key partitionKey, // 可选的分区键
      @Nullable ScanRange scanRange, // 可选的扫描范围
      @Nullable List<Scan.Ordering> sortOrders, // 可选的排序配置
      @Nullable List<String> projectionColumns, // 可选的列投影列表
      int limit) { // 结果数量限制
    // If no partition key is provided a scan all is created
    if (partitionKey == null) { // 如果没有提供分区键，则创建全表扫描
      ScanBuilder.BuildableScanAll buildableScanAll = // 创建全表扫描构建器
          Scan.newBuilder().namespace(namespace).table(table).all(); // 使用构建器模式设置命名空间、表名并启用全表扫描

      // projection columns
      if (projectionColumns != null && !projectionColumns.isEmpty()) { // 如果指定了列投影列表且不为空
        buildableScanAll.projections(projectionColumns); // 设置列投影，只返回指定的列
      } // 结束if

      if (sortOrders != null && !sortOrders.isEmpty()) { // 如果指定了排序配置且不为空
        for (Scan.Ordering sort : sortOrders) { // 遍历排序配置列表
          buildableScanAll.ordering(sort); // 设置每个排序规则
        } // 结束for循环
      } // 结束if

      // limit
      if (limit > 0) { // 如果设置了限制且大于0
        buildableScanAll.limit(limit); // 设置扫描结果的最大数量
      } // 结束if
      return buildableScanAll.build(); // 构建并返回Scan对象
    } // 结束if

    // Create a scan with partition key (not a scan all)
    ScanBuilder.BuildableScan buildableScan = // 创建带分区键的扫描构建器
        Scan.newBuilder().namespace(namespace).table(table).partitionKey(partitionKey); // 设置命名空间、表名和分区键

    // Set the scan boundary
    if (scanRange != null) { // 如果指定了扫描范围
      // Set boundary start
      if (scanRange.getScanStartKey() != null) { // 如果设置了起始键
        buildableScan.start(scanRange.getScanStartKey(), scanRange.isStartInclusive()); // 设置扫描起始键和是否包含起始值
      } // 结束if

      // with end
      if (scanRange.getScanEndKey() != null) { // 如果设置了结束键
        buildableScan.end(scanRange.getScanEndKey(), scanRange.isEndInclusive()); // 设置扫描结束键和是否包含结束值
      } // 结束if
    } // 结束if

    // clustering order
    if (sortOrders != null && !sortOrders.isEmpty()) { // 如果指定了排序配置且不为空
      for (Scan.Ordering sort : sortOrders) { // 遍历排序配置列表
        buildableScan.ordering(sort); // 设置每个排序规则，控制聚类键的排序
      } // 结束for循环
    } // 结束if

    // projections
    if (projectionColumns != null && !projectionColumns.isEmpty()) { // 如果指定了列投影列表且不为空
      buildableScan.projections(projectionColumns); // 设置列投影，只返回指定的列
    } // 结束if

    // limit
    if (limit > 0) { // 如果设置了限制且大于0
      buildableScan.limit(limit); // 设置扫描结果的最大数量
    } // 结束if
    return buildableScan.build(); // 构建并返回Scan对象
  } // 结束createScan方法

  /**
   * Return a ScalarDB get based on provided parameters
   *
   * @param namespace Namespace name
   * @param table Table name
   * @param partitionKey Partition key
   * @param clusteringKey Optional clustering key for get
   * @return ScalarDB Get instance
   */
  private Get createGetWith( // 根据提供的参数创建ScalarDB Get操作的内部方法
      String namespace, String table, Key partitionKey, @Nullable Key clusteringKey) { // 接收命名空间、表名、分区键和可选的聚类键
    GetBuilder.BuildableGetWithPartitionKey buildable = // 创建Get操作构建器
        Get.newBuilder().namespace(namespace).table(table).partitionKey(partitionKey); // 设置命名空间、表名和分区键
    if (clusteringKey != null) { // 如果提供了聚类键
      buildable.clusteringKey(clusteringKey); // 设置聚类键，用于精确查询
    } // 结束if
    return buildable.build(); // 构建并返回Get对象
  } // 结束createGetWith方法

  /**
   * Return a ScalarDB put based on provided parameters
   *
   * @param namespace Namespace name
   * @param table Table name
   * @param partitionKey Partition key
   * @param clusteringKey Optional clustering key
   * @param columns List of column values
   * @return ScalarDB Put Instance
   */
  private Put createPutWith( // 根据提供的参数创建ScalarDB Put操作的内部方法
      String namespace, // 命名空间
      String table, // 表名称
      Key partitionKey, // 分区键
      @Nullable Key clusteringKey, // 可选的聚类键
      List<Column<?>> columns) { // 列值列表
    Buildable buildable = // 创建Put操作构建器
        Put.newBuilder().namespace(namespace).table(table).partitionKey(partitionKey); // 设置命名空间、表名和分区键
    if (clusteringKey != null) { // 如果提供了聚类键
      buildable.clusteringKey(clusteringKey); // 设置聚类键
    } // 结束if

    for (Column<?> column : columns) { // 遍历所有列
      buildable.value(column); // 将每个列值添加到Put操作中
    } // 结束for循环
    return buildable.build(); // 构建并返回Put对象
  } // 结束createPutWith方法

  private String keysToString(Key partitionKey, Key clusteringKey) { // 将键转换为字符串的辅助方法，用于日志记录
    if (clusteringKey != null) { // 如果有聚类键
      return partitionKey.toString() + "," + clusteringKey; // 返回分区键和聚类键的组合字符串
    } else { // 如果没有聚类键
      return partitionKey.toString(); // 只返回分区键的字符串
    } // 结束if-else
  } // 结束keysToString方法
} // 结束ScalarDbDao类