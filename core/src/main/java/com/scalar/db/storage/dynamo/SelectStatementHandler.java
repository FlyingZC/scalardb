package com.scalar.db.storage.dynamo;

import static com.google.common.base.Preconditions.checkNotNull;

import com.google.common.primitives.UnsignedBytes;
import com.scalar.db.api.Consistency;
import com.scalar.db.api.Get;
import com.scalar.db.api.Scan;
import com.scalar.db.api.Scan.Ordering;
import com.scalar.db.api.Scan.Ordering.Order;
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
import com.scalar.db.storage.dynamo.bytes.BytesUtils;
import com.scalar.db.storage.dynamo.bytes.KeyBytesEncoder;
import com.scalar.db.util.ScalarDbUtils;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.annotation.Nonnull;
import javax.annotation.concurrent.ThreadSafe;
import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.DynamoDbException;
import software.amazon.awssdk.services.dynamodb.model.DynamoDbRequest;
import software.amazon.awssdk.services.dynamodb.model.GetItemRequest;
import software.amazon.awssdk.services.dynamodb.model.QueryRequest;
import software.amazon.awssdk.services.dynamodb.model.ScanRequest;

/**
 * A handler class for select statement
 *
 * @author Yuji Ito, Toshihiro Suzuki
 */
@ThreadSafe
public class SelectStatementHandler { // 负责处理 DynamoDB 选择操作的处理器类，将 ScalarDB 的 Get/Scan 操作转换为 DynamoDB 的查询请求，支持多种查询方式包括主键查询、范围查询、全表扫描和二级索引查询
  private final DynamoDbClient client; // DynamoDB 客户端，用于执行实际的数据库查询操作
  private final TableMetadataManager metadataManager; // 表元数据管理器，用于获取表的分区键、聚类键等元数据信息
  private final String namespacePrefix; // 命名空间前缀，用于在多租户环境下隔离不同用户的表
  private final int fetchSize; // 每次请求获取的项目数量，用于分页查询以提高性能

  /**
   * Constructs a {@code SelectStatementHandler} with the specified {@link DynamoDbClient} and a new
   * {@link TableMetadataManager}
   *
   * @param client {@code DynamoDbClient}
   * @param metadataManager {@code TableMetadataManager}
   * @param namespacePrefix a namespace prefix
   * @param fetchSize the number of items to fetch in each request
   */
  @SuppressFBWarnings("EI_EXPOSE_REP2")
  public SelectStatementHandler(
      DynamoDbClient client,
      TableMetadataManager metadataManager,
      Optional<String> namespacePrefix,
      int fetchSize) { // 构造函数，初始化选择语句处理器，接收 DynamoDB 客户端、元数据管理器、命名空间前缀和每次获取的项目数量
    this.client = checkNotNull(client); // 初始化 DynamoDB 客户端，确保不为 null
    this.metadataManager = checkNotNull(metadataManager); // 初始化元数据管理器，确保不为 null
    this.namespacePrefix = namespacePrefix.orElse(""); // 初始化命名空间前缀，如果为空则使用空字符串
    this.fetchSize = fetchSize; // 初始化每次获取的项目数量
  }

  @Nonnull
  public Scanner handle(Selection selection) throws ExecutionException { // 处理选择操作的主入口方法，根据选择操作类型调用相应的执行方法，返回结果扫描器
    TableMetadata tableMetadata = metadataManager.getTableMetadata(selection); // 获取表的元数据信息，包括分区键、聚类键等
    if (selection instanceof Get) { // 如果选择操作是 Get 操作
      selection = copyAndAppendNamespacePrefix((Get) selection); // 复制并追加命名空间前缀到 Get 操作
    } else { // 如果选择操作是 Scan 操作
      selection = copyAndAppendNamespacePrefix((Scan) selection); // 复制并追加命名空间前缀到 Scan 操作
    }

    try { // 尝试执行选择操作
      if (!(selection instanceof ScanAll) // 如果不是全表扫描操作
          && ScalarDbUtils.isSecondaryIndexSpecified(selection, tableMetadata)) { // 并且指定了二级索引
        return executeScanWithIndex(selection, tableMetadata); // 使用二级索引执行扫描操作
      }

      if (selection instanceof Get) { // 如果是 Get 操作
        return executeGet((Get) selection, tableMetadata); // 执行 Get 查询
      } else if (selection instanceof ScanAll) { // 如果是全表扫描操作
        return executeFullScan((ScanAll) selection, tableMetadata); // 执行全表扫描
      } else { // 否则是普通的 Scan 操作
        return executeScan((Scan) selection, tableMetadata); // 执行带条件的扫描操作
      }
    } catch (DynamoDbException e) { // 捕获 DynamoDB 异常
      throw new ExecutionException( // 抛出执行异常
          CoreError.DYNAMO_ERROR_OCCURRED_IN_SELECTION.buildMessage(e.getMessage()), e); // 构建包含 DynamoDB 错误信息的异常消息
    }
  }

  private Scanner executeGet(Get get, TableMetadata tableMetadata) { // 执行 Get 操作，通过主键查询单个项目
    DynamoOperation dynamoOperation = new DynamoOperation(get, tableMetadata); // 创建 DynamoDB 操作对象，封装 Get 操作和表元数据

    GetItemRequest.Builder builder = // 构建 DynamoDB GetItem 请求
        GetItemRequest.builder()
            .tableName(dynamoOperation.getTableName()) // 设置表名
            .key(dynamoOperation.getKeyMap()); // 设置主键映射

    if (!get.getProjections().isEmpty()) { // 如果指定了投影列（只查询特定列）
      Map<String, String> expressionAttributeNames = new HashMap<>(); // 创建表达式属性名映射
      projectionExpression(builder, get, expressionAttributeNames); // 构建投影表达式
      builder.expressionAttributeNames(expressionAttributeNames); // 设置表达式属性名
    }

    if (get.getConsistency() != Consistency.EVENTUAL) { // 如果一致性级别不是最终一致性
      builder.consistentRead(true); // 设置为强一致性读取
    }

    return new GetItemScanner( // 返回 GetItem 扫描器
        client, builder.build(), new ResultInterpreter(get.getProjections(), tableMetadata)); // 使用客户端、构建的请求和结果解释器创建扫描器
  }

  private Scanner executeScanWithIndex(Selection selection, TableMetadata tableMetadata) { // 使用二级索引执行扫描操作
    DynamoOperation dynamoOperation = new DynamoOperation(selection, tableMetadata); // 创建 DynamoDB 操作对象
    Column<?> keyColumn = selection.getPartitionKey().getColumns().get(0); // 获取分区键的第一列作为索引查询的列
    String column = keyColumn.getName(); // 获取列名
    String indexTable = dynamoOperation.getGlobalIndexName(column); // 获取该列对应的全局二级索引名称
    QueryRequest.Builder builder = // 构建 DynamoDB Query 请求
        QueryRequest.builder().tableName(dynamoOperation.getTableName()).indexName(indexTable); // 设置表名和索引名

    String expressionColumnName = DynamoOperation.COLUMN_NAME_ALIAS + "0"; // 创建表达式列名别名
    String condition = expressionColumnName + " = " + DynamoOperation.VALUE_ALIAS + "0"; // 构建键条件表达式
    ValueBinder binder = new ValueBinder(DynamoOperation.VALUE_ALIAS); // 创建值绑定器
    keyColumn.accept(binder); // 将列值绑定到绑定器
    Map<String, AttributeValue> bindMap = binder.build(); // 构建绑定映射
    builder.keyConditionExpression(condition).expressionAttributeValues(bindMap); // 设置键条件表达式和表达式属性值

    Map<String, String> expressionAttributeNames = new HashMap<>(); // 创建表达式属性名映射
    expressionAttributeNames.put(expressionColumnName, column); // 将列名映射到表达式列名别名

    if (!selection.getProjections().isEmpty()) { // 如果指定了投影列
      projectionExpression(builder, selection, expressionAttributeNames); // 构建投影表达式
    }

    builder.expressionAttributeNames(expressionAttributeNames); // 设置表达式属性名

    int limit = 0; // 初始化限制数量为 0
    if (selection instanceof Scan) { // 如果选择操作是 Scan 类型
      Scan scan = (Scan) selection; // 转换为 Scan 对象
      limit = scan.getLimit(); // 获取扫描限制数量
    }

    com.scalar.db.storage.dynamo.request.QueryRequest request = // 创建 ScalarDB 的 QueryRequest 包装器
        new com.scalar.db.storage.dynamo.request.QueryRequest(client, builder.build()); // 使用客户端和构建的请求创建
    return new QueryScanner( // 返回 Query 扫描器
        request, // 请求对象
        fetchSize, // 每次获取的项目数量
        limit, // 总限制数量
        new ResultInterpreter(selection.getProjections(), tableMetadata)); // 结果解释器
  }

  private Scanner executeScan(Scan scan, TableMetadata tableMetadata) { // 执行带条件的 Scan 操作，使用 DynamoDB Query API
    DynamoOperation dynamoOperation = new DynamoOperation(scan, tableMetadata); // 创建 DynamoDB 操作对象
    QueryRequest.Builder builder = QueryRequest.builder().tableName(dynamoOperation.getTableName()); // 构建 Query 请求，设置表名

    if (!setConditions(builder, scan, tableMetadata)) { // 设置查询条件，如果设置失败
      // if setConditions() fails, return an empty scanner
      return new EmptyScanner(); // 返回空扫描器
    }

    if (!scan.getOrderings().isEmpty()) { // 如果指定了排序
      Ordering ordering = scan.getOrderings().get(0); // 获取第一个排序条件
      if (ordering.getOrder() != tableMetadata.getClusteringOrder(ordering.getColumnName())) { // 如果排序顺序与表的聚类键顺序不同
        // reverse scan
        builder.scanIndexForward(false); // 设置为反向扫描
      }
    }

    if (!scan.getProjections().isEmpty()) { // 如果指定了投影列
      Map<String, String> expressionAttributeNames = new HashMap<>(); // 创建表达式属性名映射
      projectionExpression(builder, scan, expressionAttributeNames); // 构建投影表达式
      builder.expressionAttributeNames(expressionAttributeNames); // 设置表达式属性名
    }

    if (scan.getConsistency() != Consistency.EVENTUAL) { // 如果一致性级别不是最终一致性
      builder.consistentRead(true); // 设置为强一致性读取
    }

    com.scalar.db.storage.dynamo.request.QueryRequest queryRequest = // 创建 ScalarDB 的 QueryRequest 包装器
        new com.scalar.db.storage.dynamo.request.QueryRequest(client, builder.build()); // 使用客户端和构建的请求创建
    return new QueryScanner( // 返回 Query 扫描器
        queryRequest, // 请求对象
        fetchSize, // 每次获取的项目数量
        scan.getLimit(), // 总限制数量
        new ResultInterpreter(scan.getProjections(), tableMetadata)); // 结果解释器
  }

  private Scanner executeFullScan(ScanAll scan, TableMetadata tableMetadata) { // 执行全表扫描操作，使用 DynamoDB Scan API
    DynamoOperation dynamoOperation = new DynamoOperation(scan, tableMetadata); // 创建 DynamoDB 操作对象
    ScanRequest.Builder builder = ScanRequest.builder().tableName(dynamoOperation.getTableName()); // 构建 Scan 请求，设置表名

    if (!scan.getProjections().isEmpty()) { // 如果指定了投影列
      Map<String, String> expressionAttributeNames = new HashMap<>(); // 创建表达式属性名映射
      projectionExpression(builder, scan, expressionAttributeNames); // 构建投影表达式
      builder.expressionAttributeNames(expressionAttributeNames); // 设置表达式属性名
    }

    if (scan.getConsistency() != Consistency.EVENTUAL) { // 如果一致性级别不是最终一致性
      builder.consistentRead(true); // 设置为强一致性读取
    }

    com.scalar.db.storage.dynamo.request.ScanRequest requestWrapper = // 创建 ScalarDB 的 ScanRequest 包装器
        new com.scalar.db.storage.dynamo.request.ScanRequest(client, builder.build()); // 使用客户端和构建的请求创建
    return new QueryScanner( // 返回 Query 扫描器（复用 QueryScanner 处理 Scan 结果）
        requestWrapper, // 请求对象
        fetchSize, // 每次获取的项目数量
        scan.getLimit(), // 总限制数量
        new ResultInterpreter(scan.getProjections(), tableMetadata)); // 结果解释器
  }

  private void projectionExpression( // 构建投影表达式，用于只查询特定的列
      DynamoDbRequest.Builder builder, // DynamoDB 请求构建器
      Selection selection, // 选择操作对象
      Map<String, String> expressionAttributeNames) { // 表达式属性名映射
    assert builder instanceof GetItemRequest.Builder // 断言构建器是 GetItemRequest.Builder
        || builder instanceof QueryRequest.Builder // 或 QueryRequest.Builder
        || builder instanceof ScanRequest.Builder; // 或 ScanRequest.Builder

    List<String> projections = new ArrayList<>(selection.getProjections().size()); // 创建投影列别名列表
    for (String projection : selection.getProjections()) { // 遍历每个投影列
      String alias = DynamoOperation.COLUMN_NAME_ALIAS + expressionAttributeNames.size(); // 创建列名别名
      projections.add(alias); // 添加别名到投影列表
      expressionAttributeNames.put(alias, projection); // 将别名映射到实际列名
    }
    String projectionExpression = String.join(",", projections); // 用逗号连接所有别名形成投影表达式

    if (builder instanceof GetItemRequest.Builder) { // 如果是 GetItem 请求
      ((GetItemRequest.Builder) builder).projectionExpression(projectionExpression); // 设置 GetItem 的投影表达式
    } else if (builder instanceof QueryRequest.Builder) { // 如果是 Query 请求
      ((QueryRequest.Builder) builder).projectionExpression(projectionExpression); // 设置 Query 的投影表达式
    } else { // 否则是 Scan 请求
      ((ScanRequest.Builder) builder).projectionExpression(projectionExpression); // 设置 Scan 的投影表达式
    }
  }

  private boolean setConditions( // 设置 Query 请求的查询条件，包括分区键和聚类键条件
      QueryRequest.Builder builder, Scan scan, TableMetadata tableMetadata) { // 请求构建器、扫描操作和表元数据
    List<String> conditions = new ArrayList<>(); // 条件表达式列表
    Map<String, AttributeValue> bindMap = new HashMap<>(); // 绑定值映射

    setConditionForPartitionKey(scan, tableMetadata, conditions, bindMap); // 设置分区键条件

    // If the scan is for DESC clustering order, use the end clustering key as a start key and the
    // start clustering key as an end key
    boolean scanForDescClusteringOrder = isScanForDescClusteringOrder(scan, tableMetadata); // 判断是否为降序聚类键扫描
    Optional<Key> startKey = // 获取起始键，如果是降序则使用结束键作为起始键
        scanForDescClusteringOrder ? scan.getEndClusteringKey() : scan.getStartClusteringKey();
    boolean startInclusive = // 获取起始键是否包含，如果是降序则使用结束键的包含性
        scanForDescClusteringOrder ? scan.getEndInclusive() : scan.getStartInclusive();
    Optional<Key> endKey = // 获取结束键，如果是降序则使用起始键作为结束键
        scanForDescClusteringOrder ? scan.getStartClusteringKey() : scan.getEndClusteringKey();
    boolean endInclusive = // 获取结束键是否包含，如果是降序则使用起始键的包含性
        scanForDescClusteringOrder ? scan.getStartInclusive() : scan.getEndInclusive();

    if (startKey.isPresent() && endKey.isPresent()) { // 如果同时指定了起始键和结束键
      if (!setBetweenCondition( // 设置 BETWEEN 条件
          startKey.get(), startInclusive, endKey.get(), endInclusive, tableMetadata, conditions, bindMap)) {
        return false; // 如果设置失败返回 false
      }
    } else { // 如果只指定了起始键或结束键
      if (startKey.isPresent()) { // 如果指定了起始键
        if (startKey.get().size() == 1) { // 如果起始键只有一个值
          if (!setStartCondition( // 设置起始条件
              startKey.get(), startInclusive, tableMetadata, conditions, bindMap)) {
            return false; // 如果设置失败返回 false
          }
        } else { // 如果起始键有多个值
          // if a start key with multiple values specified and no end key specified, use between
          // condition and use a key based on the start key without the last value as an end key
          if (!setBetweenCondition( // 使用 BETWEEN 条件，将起始键去掉最后一个值作为结束键
              startKey.get(), startInclusive, getKeyWithoutLastValue(startKey.get()), true, tableMetadata, conditions, bindMap)) {
            return false; // 如果设置失败返回 false
          }
        }
      }

      if (endKey.isPresent()) { // 如果指定了结束键
        if (endKey.get().size() == 1) { // 如果结束键只有一个值
          setEndCondition(endKey.get(), endInclusive, tableMetadata, conditions, bindMap); // 设置结束条件
        } else { // 如果结束键有多个值
          // if an end key with multiple values specified and no start key specified, use between
          // condition and use a key based on the end key without the last value as a start key
          if (!setBetweenCondition( // 使用 BETWEEN 条件，将结束键去掉最后一个值作为起始键
              getKeyWithoutLastValue(endKey.get()), true, endKey.get(), endInclusive, tableMetadata, conditions, bindMap)) {
            return false; // 如果设置失败返回 false
          }
        }
      }
    }

    builder // 设置键条件表达式和表达式属性值
        .keyConditionExpression(String.join(" AND ", conditions)) // 用 AND 连接所有条件
        .expressionAttributeValues(bindMap); // 设置绑定值
    return true; // 返回 true 表示设置成功
  }

  private Key getKeyWithoutLastValue(Key originalKey) { // 获取去掉最后一个值的键，用于构建 BETWEEN 条件
    Key.Builder keyBuilder = Key.newBuilder(); // 创建键构建器
    List<Column<?>> columns = originalKey.getColumns(); // 获取原始键的所有列
    for (int i = 0; i < columns.size() - 1; i++) { // 遍历除最后一个列之外的所有列
      keyBuilder.add(columns.get(i)); // 将列添加到键构建器
    }
    return keyBuilder.build(); // 构建并返回新键
  }

  private void setConditionForPartitionKey( // 设置分区键条件
      Scan scan, // 扫描操作
      TableMetadata tableMetadata, // 表元数据
      List<String> conditions, // 条件表达式列表
      Map<String, AttributeValue> bindMap) { // 绑定值映射
    conditions.add(DynamoOperation.PARTITION_KEY + " = " + DynamoOperation.PARTITION_KEY_ALIAS); // 添加分区键等值条件

    DynamoOperation dynamoOperation = new DynamoOperation(scan, tableMetadata); // 创建 DynamoDB 操作对象
    ByteBuffer concatenatedPartitionKey = dynamoOperation.getConcatenatedPartitionKey(); // 获取拼接后的分区键
    bindMap.put( // 将分区键值绑定到映射
        DynamoOperation.PARTITION_KEY_ALIAS, // 使用分区键别名
        AttributeValue.builder().b(SdkBytes.fromByteBuffer(concatenatedPartitionKey)).build()); // 将字节缓冲区转换为 AttributeValue
  }

  private boolean setBetweenCondition( // 设置 BETWEEN 条件，处理包含/不包含边界的情况
      Key startKey, // 起始键
      boolean startInclusive, // 起始键是否包含
      Key endKey, // 结束键
      boolean endInclusive, // 结束键是否包含
      TableMetadata tableMetadata, // 表元数据
      List<String> conditions, // 条件表达式列表
      Map<String, AttributeValue> bindMap) { // 绑定值映射

    ByteBuffer startKeyBytes = getKeyBytes(startKey, tableMetadata); // 获取起始键的字节表示
    if (!startInclusive) { // 如果起始键不包含
      // if exclusive scan for the start key, we use the closest next bytes of the start key bytes
      Optional<ByteBuffer> closestNextBytes = BytesUtils.getClosestNextBytes(startKeyBytes); // 获取起始键的最近下一个字节值
      if (!closestNextBytes.isPresent()) { // 如果找不到下一个字节值
        // if we can't find the closest next bytes of the start key bytes, return false. That means
        // we should return empty results in this case
        return false; // 返回 false 表示应返回空结果
      }
      startKeyBytes = closestNextBytes.get(); // 使用下一个字节值作为起始键
    }

    ByteBuffer endKeyBytes = getKeyBytes(endKey, tableMetadata); // 获取结束键的字节表示
    boolean fullClusteringKeySpecified = // 判断是否指定了完整的聚类键
        endKey.size() == tableMetadata.getClusteringKeyNames().size();
    if (fullClusteringKeySpecified) { // 如果指定了完整的聚类键
      if (!endInclusive) { // 如果结束键不包含
        // if full end key specified, and it's an exclusive scan for the end key, we use the closest
        // previous bytes of the end key bytes for the between condition
        Optional<ByteBuffer> closestPreviousBytes = BytesUtils.getClosestPreviousBytes(endKeyBytes); // 获取结束键的最近前一个字节值
        if (!closestPreviousBytes.isPresent()) { // 如果找不到前一个字节值
          // if we can't find the closest previous bytes of the end key bytes, return false. That
          // means we should return empty results in this case
          return false; // 返回 false 表示应返回空结果
        }
        endKeyBytes = closestPreviousBytes.get(); // 使用前一个字节值作为结束键
      }
    } else { // 如果只指定了部分聚类键
      if (endInclusive) { // 如果结束键包含
        // if partial end key specified, and it's an inclusive scan for the end key, we use the
        // closest next bytes of the end key bytes for the between condition
        Optional<ByteBuffer> closestNextBytes = BytesUtils.getClosestNextBytes(endKeyBytes); // 获取结束键的最近下一个字节值
        if (!closestNextBytes.isPresent()) { // 如果找不到下一个字节值
          // if we can't find the closest next bytes of the end key bytes, set start condition with
          // the start key
          return setStartCondition(startKey, startInclusive, tableMetadata, conditions, bindMap); // 降级为只设置起始条件
        }
        endKeyBytes = closestNextBytes.get(); // 使用下一个字节值作为结束键
      }
    }

    byte[] start = BytesUtils.toBytes(startKeyBytes); // 将起始键字节缓冲区转换为字节数组
    byte[] end = BytesUtils.toBytes(endKeyBytes); // 将结束键字节缓冲区转换为字节数组
    if (UnsignedBytes.lexicographicalComparator().compare(start, end) > 0) { // 如果起始键字节大于结束键字节
      // if the start key bytes are greater than the end key bytes, return false. That means we
      // should return empty results in this case. This situation could happen when full clustering
      // keys specified and scanning exclusively
      return false; // 返回 false 表示应返回空结果
    }

    conditions.add( // 添加 BETWEEN 条件表达式
        DynamoOperation.CLUSTERING_KEY // 聚类键
            + " BETWEEN " // BETWEEN 关键字
            + DynamoOperation.START_CLUSTERING_KEY_ALIAS // 起始聚类键别名
            + " AND " // AND 关键字
            + DynamoOperation.END_CLUSTERING_KEY_ALIAS); // 结束聚类键别名

    bindMap.put( // 绑定起始聚类键值
        DynamoOperation.START_CLUSTERING_KEY_ALIAS, // 起始聚类键别名
        AttributeValue.builder().b(SdkBytes.fromByteArray(start)).build()); // 将字节数组转换为 AttributeValue
    bindMap.put( // 绑定结束聚类键值
        DynamoOperation.END_CLUSTERING_KEY_ALIAS, // 结束聚类键别名
        AttributeValue.builder().b(SdkBytes.fromByteArray(end)).build()); // 将字节数组转换为 AttributeValue

    return true; // 返回 true 表示设置成功
  }

  private boolean setStartCondition( // 设置起始条件（>= 或 >）
      Key startKey, // 起始键
      boolean startInclusive, // 起始键是否包含
      TableMetadata tableMetadata, // 表元数据
      List<String> conditions, // 条件表达式列表
      Map<String, AttributeValue> bindMap) { // 绑定值映射
    ByteBuffer startKeyBytes = getKeyBytes(startKey, tableMetadata); // 获取起始键的字节表示

    boolean fullClusteringKeySpecified = // 判断是否指定了完整的聚类键
        startKey.size() == tableMetadata.getClusteringKeyNames().size();
    if (fullClusteringKeySpecified) { // 如果指定了完整的聚类键
      conditions.add( // 添加起始条件表达式
          DynamoOperation.CLUSTERING_KEY // 聚类键
              + (startInclusive ? " >= " : " > ") // 根据包含性选择 >= 或 >
              + DynamoOperation.START_CLUSTERING_KEY_ALIAS); // 起始聚类键别名
      bindMap.put( // 绑定起始聚类键值
          DynamoOperation.START_CLUSTERING_KEY_ALIAS, // 起始聚类键别名
          AttributeValue.builder().b(SdkBytes.fromByteBuffer(startKeyBytes)).build()); // 将字节缓冲区转换为 AttributeValue
    } else { // 如果只指定了部分聚类键
      if (startInclusive) { // 如果起始键包含
        conditions.add( // 添加 >= 条件
            DynamoOperation.CLUSTERING_KEY + " >= " + DynamoOperation.START_CLUSTERING_KEY_ALIAS);
        bindMap.put( // 绑定起始聚类键值
            DynamoOperation.START_CLUSTERING_KEY_ALIAS, // 起始聚类键别名
            AttributeValue.builder().b(SdkBytes.fromByteBuffer(startKeyBytes)).build()); // 将字节缓冲区转换为 AttributeValue
      } else { // 如果起始键不包含
        // if partial start key specified, and it's an exclusive scan for the start key, we use
        // the closest next bytes of the start key bytes for the grater than or equal condition
        Optional<ByteBuffer> closestNextBytes = BytesUtils.getClosestNextBytes(startKeyBytes); // 获取起始键的最近下一个字节值
        if (closestNextBytes.isPresent()) { // 如果找到下一个字节值
          conditions.add( // 添加 >= 条件
              DynamoOperation.CLUSTERING_KEY + " >= " + DynamoOperation.START_CLUSTERING_KEY_ALIAS);
          bindMap.put( // 绑定起始聚类键值
              DynamoOperation.START_CLUSTERING_KEY_ALIAS, // 起始聚类键别名
              AttributeValue.builder().b(SdkBytes.fromByteBuffer(closestNextBytes.get())).build()); // 将下一个字节值转换为 AttributeValue
        } else { // 如果找不到下一个字节值
          // if we can't find the closest next bytes of the start key bytes, return false. That
          // means we should return empty results in this case
          return false; // 返回 false 表示应返回空结果
        }
      }
    }
    return true; // 返回 true 表示设置成功
  }

  private void setEndCondition( // 设置结束条件（<= 或 <）
      Key endKey, // 结束键
      boolean endInclusive, // 结束键是否包含
      TableMetadata tableMetadata, // 表元数据
      List<String> conditions, // 条件表达式列表
      Map<String, AttributeValue> bindMap) { // 绑定值映射
    ByteBuffer endKeyBytes = getKeyBytes(endKey, tableMetadata); // 获取结束键的字节表示

    boolean fullClusteringKeySpecified = // 判断是否指定了完整的聚类键
        endKey.size() == tableMetadata.getClusteringKeyNames().size();
    if (fullClusteringKeySpecified) { // 如果指定了完整的聚类键
      conditions.add( // 添加结束条件表达式
          DynamoOperation.CLUSTERING_KEY // 聚类键
              + (endInclusive ? " <= " : " < ") // 根据包含性选择 <= 或 <
              + DynamoOperation.END_CLUSTERING_KEY_ALIAS); // 结束聚类键别名
      bindMap.put( // 绑定结束聚类键值
          DynamoOperation.END_CLUSTERING_KEY_ALIAS, // 结束聚类键别名
          AttributeValue.builder().b(SdkBytes.fromByteBuffer(endKeyBytes)).build()); // 将字节缓冲区转换为 AttributeValue
    } else { // 如果只指定了部分聚类键
      if (endInclusive) { // 如果结束键包含
        // if partial end key specified, and it's an inclusive scan for the end key, we use the
        // closest next bytes of the end key bytes for the less than condition
        BytesUtils.getClosestNextBytes(endKeyBytes) // 获取结束键的最近下一个字节值
            .ifPresent( // 如果找到下一个字节值
                k -> { // 使用 lambda 表达式处理
                  conditions.add( // 添加 < 条件
                      DynamoOperation.CLUSTERING_KEY // 聚类键
                          + " < " // 小于操作符
                          + DynamoOperation.END_CLUSTERING_KEY_ALIAS); // 结束聚类键别名
                  bindMap.put( // 绑定结束聚类键值
                      DynamoOperation.END_CLUSTERING_KEY_ALIAS, // 结束聚类键别名
                      AttributeValue.builder().b(SdkBytes.fromByteBuffer(k)).build()); // 将下一个字节值转换为 AttributeValue
                });
      } else { // 如果结束键不包含
        conditions.add( // 添加 < 条件
            DynamoOperation.CLUSTERING_KEY + " < " + DynamoOperation.END_CLUSTERING_KEY_ALIAS);
        bindMap.put( // 绑定结束聚类键值
            DynamoOperation.END_CLUSTERING_KEY_ALIAS, // 结束聚类键别名
            AttributeValue.builder().b(SdkBytes.fromByteBuffer(endKeyBytes)).build()); // 将字节缓冲区转换为 AttributeValue
      }
    }
  }

  private ByteBuffer getKeyBytes(Key key, TableMetadata tableMetadata) { // 将键编码为字节缓冲区
    return new KeyBytesEncoder().encode(key, tableMetadata.getClusteringOrders()); // 使用键字节编码器将键编码为字节缓冲区，考虑聚类键的排序顺序
  }

  private boolean isScanForDescClusteringOrder(Scan scan, TableMetadata tableMetadata) { // 判断扫描是否针对降序聚类键
    if (scan.getStartClusteringKey().isPresent()) { // 如果指定了起始聚类键
      Key startClusteringKey = scan.getStartClusteringKey().get(); // 获取起始聚类键
      String lastValueName = // 获取最后一个聚类键列的名称
          startClusteringKey.getColumns().get(startClusteringKey.size() - 1).getName();
      return tableMetadata.getClusteringOrder(lastValueName) == Order.DESC; // 判断该列的排序顺序是否为降序
    }
    if (scan.getEndClusteringKey().isPresent()) { // 如果指定了结束聚类键
      Key endClusteringKey = scan.getEndClusteringKey().get(); // 获取结束聚类键
      String lastValueName = // 获取最后一个聚类键列的名称
          endClusteringKey.getColumns().get(endClusteringKey.size() - 1).getName();
      return tableMetadata.getClusteringOrder(lastValueName) == Order.DESC; // 判断该列的排序顺序是否为降序
    }
    return false; // 默认返回 false
  }

  private Get copyAndAppendNamespacePrefix(Get get) { // 复制 Get 操作并追加命名空间前缀
    assert get.forNamespace().isPresent(); // 断言 Get 操作指定了命名空间
    return Get.newBuilder(get).namespace(namespacePrefix + get.forNamespace().get()).build(); // 使用构建器创建新的 Get 操作，追加命名空间前缀
  }

  private Scan copyAndAppendNamespacePrefix(Scan scan) { // 复制 Scan 操作并追加命名空间前缀
    assert scan.forNamespace().isPresent(); // 断言 Scan 操作指定了命名空间
    return Scan.newBuilder(scan).namespace(namespacePrefix + scan.forNamespace().get()).build(); // 使用构建器创建新的 Scan 操作，追加命名空间前缀
  }
}
