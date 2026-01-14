package com.scalar.db.storage.objectstorage;

import com.google.common.collect.Ordering;
import com.scalar.db.api.Get;
import com.scalar.db.api.Scan;
import com.scalar.db.api.ScanAll;
import com.scalar.db.api.Scanner;
import com.scalar.db.api.Selection;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.common.CoreError;
import com.scalar.db.common.EmptyScanner;
import com.scalar.db.common.TableMetadataManager;
import com.scalar.db.exception.storage.ExecutionException;
import com.scalar.db.io.Column;
import com.scalar.db.io.Key;
import com.scalar.db.util.ScalarDbUtils;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import javax.annotation.Nonnull;
import javax.annotation.concurrent.ThreadSafe;

@ThreadSafe
public class SelectStatementHandler extends StatementHandler { // 负责处理对象存储的选择查询操作，包括 Get、Scan 和 ScanAll，是 StatementHandler 的子类，专门处理读取操作
  public SelectStatementHandler( // 构造函数，初始化选择语句处理器
      ObjectStorageWrapper wrapper, TableMetadataManager metadataManager) { // 参数：对象存储包装器和表元数据管理器
    super(wrapper, metadataManager); // 调用父类构造函数，初始化包装器和元数据管理器
  }

  @Nonnull
  public Scanner handle(Selection selection) throws ExecutionException { // 处理选择操作，根据选择类型返回相应的扫描器，参数为选择操作对象，返回扫描器用于遍历结果
    TableMetadata tableMetadata = metadataManager.getTableMetadata(selection); // 从元数据管理器获取表的元数据信息
    if (ScalarDbUtils.isSecondaryIndexSpecified(selection, tableMetadata)) { // 检查是否指定了二级索引
      throw new UnsupportedOperationException( // 对象存储不支持二级索引，抛出不支持操作异常
          CoreError.OBJECT_STORAGE_INDEX_NOT_SUPPORTED.buildMessage()); // 构建并抛出不支持索引的错误消息
    }
    if (selection instanceof Get) { // 判断选择操作是否为 Get 操作
      return executeGet((Get) selection, tableMetadata); // 执行 Get 操作并返回扫描器
    } else { // 如果不是 Get 操作
      if (selection instanceof ScanAll) { // 判断选择操作是否为 ScanAll 操作
        return executeScanAll((ScanAll) selection, tableMetadata); // 执行 ScanAll 操作并返回扫描器
      } else { // 如果是普通的 Scan 操作
        return executeScan((Scan) selection, tableMetadata); // 执行 Scan 操作并返回扫描器
      }
    }
  }

  private Scanner executeGet(Get get, TableMetadata metadata) throws ExecutionException { // 执行 Get 操作，根据主键获取单个记录
    ObjectStorageOperation operation = new ObjectStorageOperation(get, metadata); // 创建对象存储操作对象，封装 Get 操作和元数据
    ObjectStoragePartition partition = // 获取对象存储分区对象
        getPartition(getNamespace(get), getTable(get), operation.getConcatenatedPartitionKey()); // 通过命名空间、表名和拼接的分区键获取分区
    if (!partition.getRecord(operation.getRecordId()).isPresent()) { // 检查分区中是否存在指定记录 ID 的记录
      return new EmptyScanner(); // 如果记录不存在，返回空扫描器
    }
    ObjectStorageRecord record = partition.getRecord(operation.getRecordId()).get(); // 从分区中获取指定记录 ID 的记录
    return new ScannerImpl( // 创建扫描器实现对象
        Collections.singletonList(record).iterator(), // 将单个记录放入列表并创建迭代器
        new ResultInterpreter(get.getProjections(), metadata), // 创建结果解释器，用于处理投影和元数据
        1); // 设置结果数量为 1
  }

  private Scanner executeScan(Scan scan, TableMetadata metadata) throws ExecutionException { // 执行 Scan 操作，扫描指定分区范围内的记录
    ObjectStorageOperation operation = new ObjectStorageOperation(scan, metadata); // 创建对象存储操作对象，封装 Scan 操作和元数据
    ObjectStoragePartition partition = // 获取对象存储分区对象
        getPartition(getNamespace(scan), getTable(scan), operation.getConcatenatedPartitionKey()); // 通过命名空间、表名和拼接的分区键获取分区
    List<ObjectStorageRecord> records = new ArrayList<>(partition.getRecords().values()); // 获取分区中的所有记录并转换为列表

    ClusteringKeyComparator clusteringKeyComparator = new ClusteringKeyComparator(metadata); // 创建聚类键比较器，用于根据元数据比较聚类键
    Comparator<ObjectStorageRecord> cmp = // 创建记录比较器
        Comparator.comparing(ObjectStorageRecord::getClusteringKey, clusteringKeyComparator); // 使用聚类键比较器比较记录
    if (isReverseOrder(scan, metadata)) { // 检查是否需要反向排序
      cmp = cmp.reversed(); // 反转比较器顺序
    }
    records.sort(cmp); // 对记录进行排序

    // If the scan is for DESC clustering order, use the end clustering key as a start key and the
    // start clustering key as an end key // 如果扫描是针对降序聚类顺序的，则使用结束聚类键作为起始键，起始聚类键作为结束键
    boolean scanForDescClusteringOrder = isScanForDescClusteringOrder(scan, metadata); // 检查扫描是否针对降序聚类顺序
    Optional<Key> startKey = // 确定起始键
        scanForDescClusteringOrder ? scan.getEndClusteringKey() : scan.getStartClusteringKey(); // 如果是降序扫描，使用结束聚类键作为起始键，否则使用起始聚类键
    boolean startInclusive = // 确定起始键是否包含
        scanForDescClusteringOrder ? scan.getEndInclusive() : scan.getStartInclusive(); // 如果是降序扫描，使用结束键的包含标志，否则使用起始键的包含标志
    Optional<Key> endKey = // 确定结束键
        scanForDescClusteringOrder ? scan.getStartClusteringKey() : scan.getEndClusteringKey(); // 如果是降序扫描，使用起始聚类键作为结束键，否则使用结束聚类键
    boolean endInclusive = // 确定结束键是否包含
        scanForDescClusteringOrder ? scan.getStartInclusive() : scan.getEndInclusive(); // 如果是降序扫描，使用起始键的包含标志，否则使用结束键的包含标志

    if (startKey.isPresent()) { // 如果存在起始键
      records = // 根据起始键过滤记录
          filterRecordsByClusteringKeyBoundary( // 调用过滤方法
              records, startKey.get(), true, startInclusive, metadata); // 传入记录列表、起始键、是否为起始边界、是否包含、元数据
    }
    if (endKey.isPresent()) { // 如果存在结束键
      records = // 根据结束键过滤记录
          filterRecordsByClusteringKeyBoundary( // 调用过滤方法
              records, endKey.get(), false, endInclusive, metadata); // 传入记录列表、结束键、是否为起始边界（false）、是否包含、元数据
    }

    if (scan.getLimit() > 0) { // 如果设置了限制数量
      records = records.subList(0, Math.min(scan.getLimit(), records.size())); // 截取前 N 条记录，N 为限制数量和记录总数的较小值
    }

    return new ScannerImpl( // 创建扫描器实现对象
        records.iterator(), // 使用过滤后的记录列表创建迭代器
        new ResultInterpreter(scan.getProjections(), metadata), // 创建结果解释器，用于处理投影和元数据
        scan.getLimit()); // 设置限制数量
  }

  private Scanner executeScanAll(ScanAll scan, TableMetadata metadata) throws ExecutionException { // 执行 ScanAll 操作，扫描表中的所有分区
    try { // 尝试执行扫描所有操作
      List<String> partitionKeys = getPartitionKeysInTable(getNamespace(scan), getTable(scan)); // 获取表中所有的分区键
      StreamingRecordIterator iterator = // 创建流式记录迭代器
          new StreamingRecordIterator(wrapper, getNamespace(scan), getTable(scan), partitionKeys); // 使用包装器、命名空间、表名和分区键列表创建迭代器
      return new ScannerImpl( // 创建扫描器实现对象
          iterator, new ResultInterpreter(scan.getProjections(), metadata), scan.getLimit()); // 使用流式迭代器、结果解释器和限制数量
    } catch (Exception e) { // 捕获执行过程中的异常
      throw new ExecutionException( // 抛出执行异常
          CoreError.OBJECT_STORAGE_ERROR_OCCURRED_IN_SELECTION.buildMessage(e.getMessage()), e); // 构建并抛出选择操作中发生的错误消息
    }
  }

  private ObjectStoragePartition getPartition( // 获取对象存储分区
      String namespaceName, String tableName, String partitionKey) throws ExecutionException { // 参数：命名空间名称、表名称、分区键
    try { // 尝试获取分区
      Optional<ObjectStorageWrapperResponse> response = // 调用包装器的 get 方法获取响应
          wrapper.get(ObjectStorageUtils.getObjectKey(namespaceName, tableName, partitionKey)); // 使用对象存储工具构建对象键并获取数据
      if (!response.isPresent()) { // 如果响应不存在
        return new ObjectStoragePartition(Collections.emptyMap()); // 返回空的分区对象
      }
      return ObjectStoragePartition.deserialize(response.get().getPayload()); // 反序列化响应的负载并返回分区对象
    } catch (ObjectStorageWrapperException e) { // 捕获对象存储包装器异常
      throw new ExecutionException( // 抛出执行异常
          CoreError.OBJECT_STORAGE_ERROR_OCCURRED_IN_SELECTION.buildMessage(e.getMessage()), e); // 构建并抛出选择操作中发生的错误消息
    }
  }

  private List<String> getPartitionKeysInTable(String namespaceName, String tableName) // 获取表中所有的分区键
      throws ExecutionException { // 可能抛出执行异常
    try { // 尝试获取分区键
      return wrapper.getKeys(ObjectStorageUtils.getObjectKey(namespaceName, tableName, "")).stream() // 获取对象键列表并转换为流
          .map(key -> key.substring(key.lastIndexOf(ObjectStorageUtils.OBJECT_KEY_DELIMITER) + 1)) // 从键中提取分区键部分
          .filter(partition -> !partition.isEmpty()) // 过滤掉空的分区键
          .collect(Collectors.toList()); // 收集结果为列表
    } catch (Exception e) { // 捕获执行过程中的异常
      throw new ExecutionException( // 抛出执行异常
          CoreError.OBJECT_STORAGE_ERROR_OCCURRED_IN_SELECTION.buildMessage(e.getMessage()), e); // 构建并抛出选择操作中发生的错误消息
    }
  }

  private boolean isReverseOrder(Scan scan, TableMetadata metadata) { // 检查扫描是否需要反向排序
    Boolean reverse = null; // 初始化反向标志为 null
    Iterator<String> iterator = metadata.getClusteringKeyNames().iterator(); // 获取聚类键名称的迭代器
    for (Scan.Ordering ordering : scan.getOrderings()) { // 遍历扫描操作中的排序条件
      String clusteringKeyName = iterator.next(); // 获取下一个聚类键名称
      if (!ordering.getColumnName().equals(clusteringKeyName)) { // 检查排序列名是否与聚类键名称匹配
        throw new IllegalArgumentException( // 抛出非法参数异常
            CoreError.OPERATION_CHECK_ERROR_ORDERING_NOT_PROPERLY_SPECIFIED.buildMessage(scan)); // 构建并抛出排序未正确指定的错误消息
      }
      boolean isValidOrder = // 检查排序是否有效
          ordering.getOrder() != metadata.getClusteringOrder(ordering.getColumnName()); // 比较排序顺序与元数据中的聚类顺序
      if (reverse == null) { // 如果反向标志为 null（第一次检查）
        reverse = isValidOrder; // 设置反向标志为当前检查结果
      } else { // 如果反向标志已设置
        if (reverse != isValidOrder) { // 检查反向标志是否与当前检查结果一致
          throw new IllegalArgumentException( // 抛出非法参数异常
              CoreError.OPERATION_CHECK_ERROR_ORDERING_NOT_PROPERLY_SPECIFIED.buildMessage(scan)); // 构建并抛出排序未正确指定的错误消息
        }
      }
    }
    return reverse != null && reverse; // 返回是否需要反向排序
  }

  private boolean isScanForDescClusteringOrder(Scan scan, TableMetadata tableMetadata) { // 检查扫描是否针对降序聚类顺序
    if (scan.getStartClusteringKey().isPresent()) { // 如果存在起始聚类键
      Key startClusteringKey = scan.getStartClusteringKey().get(); // 获取起始聚类键
      String lastValueName = // 获取最后一个聚类键列的名称
          startClusteringKey.getColumns().get(startClusteringKey.size() - 1).getName(); // 从起始聚类键的列中获取最后一个列的名称
      return tableMetadata.getClusteringOrder(lastValueName) == Scan.Ordering.Order.DESC; // 检查该列的聚类顺序是否为降序
    }
    if (scan.getEndClusteringKey().isPresent()) { // 如果存在结束聚类键
      Key endClusteringKey = scan.getEndClusteringKey().get(); // 获取结束聚类键
      String lastValueName = // 获取最后一个聚类键列的名称
          endClusteringKey.getColumns().get(endClusteringKey.size() - 1).getName(); // 从结束聚类键的列中获取最后一个列的名称
      return tableMetadata.getClusteringOrder(lastValueName) == Scan.Ordering.Order.DESC; // 检查该列的聚类顺序是否为降序
    }
    return false; // 如果既没有起始聚类键也没有结束聚类键，返回 false
  }

  private List<ObjectStorageRecord> filterRecordsByClusteringKeyBoundary( // 根据聚类键边界过滤记录
      List<ObjectStorageRecord> records, // 记录列表
      Key clusteringKey, // 聚类键
      boolean isStart, // 是否为起始边界
      boolean isInclusive, // 是否包含边界值
      TableMetadata metadata) { // 表元数据
    for (Column<?> column : clusteringKey.getColumns()) { // 遍历聚类键的所有列
      Scan.Ordering.Order order = metadata.getClusteringOrder(column.getName()); // 获取当前列的聚类顺序
      if (clusteringKey.getColumns().indexOf(column) == clusteringKey.size() - 1) { // 如果是最后一列
        return records.stream() // 将记录列表转换为流
            .filter( // 过滤记录
                record -> { // 对每条记录进行过滤
                  Column<?> recordColumn = // 获取记录中对应列的值
                      ColumnValueMapper.convert( // 转换列值
                          record.getClusteringKey().get(column.getName()), // 获取记录中聚类键的列值
                          column.getName(), // 列名称
                          column.getDataType()); // 列数据类型
                  int cmp = // 比较记录列值与聚类键列值
                      order == Scan.Ordering.Order.ASC // 如果是升序
                          ? Ordering.natural().compare(recordColumn, column) // 使用自然顺序比较记录列和聚类键列
                          : Ordering.natural().compare(column, recordColumn); // 否则反向比较
                  if (isStart) { // 如果是起始边界
                    if (isInclusive) { // 如果包含边界值
                      return cmp >= 0; // 返回记录列值大于等于聚类键列值的记录
                    } else { // 如果不包含边界值
                      return cmp > 0; // 返回记录列值大于聚类键列值的记录
                    }
                  } else { // 如果是结束边界
                    if (isInclusive) { // 如果包含边界值
                      return cmp <= 0; // 返回记录列值小于等于聚类键列值的记录
                    } else { // 如果不包含边界值
                      return cmp < 0; // 返回记录列值小于聚类键列值的记录
                    }
                  }
                })
            .collect(Collectors.toList()); // 收集过滤后的记录为列表
      } else { // 如果不是最后一列
        List<ObjectStorageRecord> tmpRecords = new ArrayList<>(); // 创建临时记录列表
        records.forEach( // 遍历每条记录
            record -> { // 对每条记录进行处理
              Column<?> recordColumn = // 获取记录中对应列的值
                  ColumnValueMapper.convert( // 转换列值
                      record.getClusteringKey().get(column.getName()), // 获取记录中聚类键的列值
                      column.getName(), // 列名称
                      column.getDataType()); // 列数据类型
              int cmp = Ordering.natural().compare(recordColumn, column); // 比较记录列值与聚类键列值
              if (cmp == 0) { // 如果相等
                tmpRecords.add(record); // 将记录添加到临时列表
              }
            });
        if (tmpRecords.isEmpty()) { // 如果临时列表为空
          return Collections.emptyList(); // 返回空列表
        }
        records = tmpRecords; // 更新记录列表为临时列表
      }
    }
    return records; // 返回过滤后的记录列表
  }
}
