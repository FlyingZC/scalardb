package com.scalar.db.dataloader.core.tablemetadata;

import com.scalar.db.api.DistributedTransactionAdmin;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.dataloader.core.DataLoaderError;
import com.scalar.db.dataloader.core.util.TableMetadataUtil;
import com.scalar.db.exception.storage.ExecutionException;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Service for retrieving {@link TableMetadata} from ScalarDB. Provides methods to fetch metadata
 * for individual tables or a collection of tables.
 */
@SuppressWarnings("SameNameButDifferent")
@RequiredArgsConstructor
public class TableMetadataService { // 表元数据服务类，负责从ScalarDB中获取表的元数据信息，提供单个表或批量获取表元数据的功能

  private final DistributedTransactionAdmin transactionAdmin; // ScalarDB分布式事务管理器，用于执行表元数据查询操作，是服务类的核心依赖

  /**
   * Retrieves the {@link TableMetadata} for a specific namespace and table name.
   *
   * @param namespace The ScalarDB namespace.
   * @param tableName The name of the table within the specified namespace.
   * @return The {@link TableMetadata} object containing schema details of the specified table.
   * @throws TableMetadataException If the table or namespace does not exist, or if an error occurs
   *     while fetching the metadata.
   */
  public TableMetadata getTableMetadata(String namespace, String tableName) // 获取指定命名空间和表名的表元数据信息，返回包含表结构详情的TableMetadata对象
      throws TableMetadataException {
    try { // 开始尝试获取表元数据
      TableMetadata tableMetadata = transactionAdmin.getTableMetadata(namespace, tableName); // 通过事务管理器调用ScalarDB API获取指定表的元数据
      if (tableMetadata == null) { // 检查获取到的表元数据是否为空
        throw new TableMetadataException( // 如果为空则抛出表元数据异常
            DataLoaderError.MISSING_NAMESPACE_OR_TABLE.buildMessage(namespace, tableName)); // 构建命名空间或表不存在的错误消息
      }
      return tableMetadata; // 返回获取到的表元数据对象
    } catch (ExecutionException e) { // 捕获执行过程中可能发生的异常
      throw new TableMetadataException( // 将执行异常包装为表元数据异常抛出
          DataLoaderError.TABLE_METADATA_RETRIEVAL_FAILED.buildMessage(e.getMessage()), e); // 构建表元数据获取失败的消息，并保留原始异常作为原因
    }
  }

  /**
   * Retrieves the {@link TableMetadata} for a collection of table metadata requests.
   *
   * <p>Each request specifies a namespace and table name. The method consolidates the metadata into
   * a map keyed by a unique lookup key generated for each table.
   *
   * @param requests A collection of {@link TableMetadataRequest} objects specifying the tables to
   *     retrieve metadata for.
   * @return A map where the keys are unique lookup keys (namespace + table name) and the values are
   *     the corresponding {@link TableMetadata} objects.
   * @throws TableMetadataException If any of the requested tables or namespaces are missing, or if
   *     an error occurs while fetching the metadata.
   */
  public Map<String, TableMetadata> getTableMetadata(Collection<TableMetadataRequest> requests) // 批量获取多个表的元数据信息，将结果封装为以查找键为键、表元数据为值的Map返回
      throws TableMetadataException {
    Map<String, TableMetadata> metadataMap = new HashMap<>(); // 创建用于存储表元数据的Map，键为表的唯一查找键，值为对应的表元数据对象

    for (TableMetadataRequest request : requests) { // 遍历所有表元数据请求
      String namespace = request.getNamespace(); // 从请求中获取命名空间名称
      String tableName = request.getTable(); // 从请求中获取表名称
      TableMetadata tableMetadata = getTableMetadata(namespace, tableName); // 调用单个表元数据获取方法获取当前请求的表元数据
      String key = TableMetadataUtil.getTableLookupKey(namespace, tableName); // 使用工具类生成表的唯一查找键（命名空间+表名）
      metadataMap.put(key, tableMetadata); // 将查找键和对应的表元数据存入结果Map中
    }

    return metadataMap; // 返回包含所有请求表元数据的Map
  }
}
