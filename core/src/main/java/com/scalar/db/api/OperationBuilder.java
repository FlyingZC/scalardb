package com.scalar.db.api; // 定义包路径，这是 ScalarDB API 层的核心包

import com.scalar.db.io.Column; // 导入 Column 类，用于表示数据库列值
import com.scalar.db.io.Key; // 导入 Key 类，用于表示分区键或聚类键
import java.nio.ByteBuffer; // 导入 ByteBuffer 类，用于处理二进制大对象(BLOB)数据
import java.time.Instant; // 导入 Instant 类，用于表示带时区的时间戳(TIMESTAMPTZ)
import java.time.LocalDate; // 导入 LocalDate 类，用于表示日期(DATE)
import java.time.LocalDateTime; // 导入 LocalDateTime 类，用于表示时间戳(TIMESTAMP)
import java.time.LocalTime; // 导入 LocalTime 类，用于表示时间(TIME)
import java.util.Collection; // 导入 Collection 接口，用于处理集合类型的投影列
import java.util.Map; // 导入 Map 接口，用于处理属性键值对
import java.util.Set; // 导入 Set 接口，用于处理条件集合
import javax.annotation.Nullable; // 导入 Nullable 注解，用于标记可为空的参数

/**
 * This class defines common interfaces used by {@link DeleteBuilder}, {@link PutBuilder}, {@link
 * InsertBuilder}, {@link UpsertBuilder}, {@link UpdateBuilder}, {@link GetBuilder} and {@link
 * ScanBuilder} // 这个类定义了 DeleteBuilder、PutBuilder、InsertBuilder、UpsertBuilder、UpdateBuilder、GetBuilder 和 ScanBuilder 等操作构建器使用的通用接口，采用接口隔离模式，通过组合这些接口实现流式构建器模式
 */
public class OperationBuilder { // 操作构建器基类，定义了所有数据库操作构建器的通用接口，支持链式调用构建各种数据库操作对象
  public interface Namespace<T> { // 命名空间接口，用于设置操作的目标命名空间
    /**
     * Sets the specified target namespace for this operation // 设置此操作的目标命名空间
     *
     * @param namespaceName target namespace for this operation // 目标命名空间名称
     * @return the operation builder // 返回操作构建器本身，支持链式调用
     */
    T namespace(String namespaceName); // 设置操作的目标命名空间名称
  }

  public interface ClearNamespace<T> { // 清除命名空间接口，用于移除已设置的命名空间
    /**
     * Removes the namespace // 移除命名空间
     *
     * @return the operation builder // 返回操作构建器本身，支持链式调用
     */
    T clearNamespace(); // 清除已设置的命名空间
  }

  public interface Table<T> { // 表接口，用于设置操作的目标表
    /**
     * Sets the specified target table for this operation // 设置此操作的目标表
     *
     * @param tableName target table name for this operation // 目标表名称
     * @return the operation builder // 返回操作构建器本身，支持链式调用
     */
    T table(String tableName); // 设置操作的目标表名称
  }

  public interface PartitionKey<T> { // 分区键接口，用于设置操作的分区键
    /**
     * Constructs the operation with the specified partition {@link Key}. // 使用指定的分区键构建操作
     *
     * @param partitionKey a partition {@code Key} (it might be composed of multiple values) // 分区键，可能由多个值组成
     * @return the operation builder // 返回操作构建器本身，支持链式调用
     */
    T partitionKey(Key partitionKey); // 设置操作的分区键，用于确定数据在数据库中的分布位置
  }

  public interface ClusteringKey<T> { // 聚类键接口，用于设置操作的聚类键
    /**
     * Constructs the operation with the specified clustering {@link Key}. // 使用指定的聚类键构建操作
     *
     * @param clusteringKey a clustering {@code Key} (it might be composed of multiple values) // 聚类键，可能由多个值组成
     * @return the operation builder // 返回操作构建器本身，支持链式调用
     */
    T clusteringKey(Key clusteringKey); // 设置操作的聚类键，用于在分区内对数据进行排序
  }

  public interface ClearClusteringKey<T> { // 清除聚类键接口，用于移除已设置的聚类键
    /**
     * Removes the clustering key // 移除聚类键
     *
     * @return the operation builder // 返回操作构建器本身，支持链式调用
     */
    T clearClusteringKey(); // 清除已设置的聚类键
  }

  public interface Consistency<E> { // 一致性接口，用于设置操作的一致性级别
    /**
     * Sets the specified consistency level for this operation // 设置此操作的一致性级别
     *
     * @param consistency consistency level to set // 要设置的一致性级别
     * @return the operation builder // 返回操作构建器本身，支持链式调用
     */
    E consistency(com.scalar.db.api.Consistency consistency); // 设置操作的一致性级别，决定读写操作的强一致性或最终一致性
  }

  public interface Projection<T> { // 投影接口，用于指定查询操作需要返回的列
    /**
     * Appends the specified column name to the list of projections. // 将指定的列名追加到投影列表中
     *
     * @param projection a column name to project // 要投影的列名
     * @return the operation builder // 返回操作构建器本身，支持链式调用
     */
    T projection(String projection); // 添加单个投影列名到查询结果中

    /**
     * Appends the specified collection of the specified column names to the list of projections. // 将指定的列名集合追加到投影列表中
     *
     * @param projections a collection of the column names to project // 要投影的列名集合
     * @return the operation builder // 返回操作构建器本身，支持链式调用
     */
    T projections(Collection<String> projections); // 添加多个投影列名到查询结果中

    /**
     * Appends the specified collection of the specified column names to the list of projections. // 将指定的列名集合追加到投影列表中
     *
     * @param projections the column names to project // 要投影的列名数组
     * @return the operation builder // 返回操作构建器本身，支持链式调用
     */
    T projections(String... projections); // 使用可变参数方式添加多个投影列名到查询结果中
  }

  public interface ClearProjections<T> { // 清除投影接口，用于移除已设置的所有投影列
    /**
     * Clears the list of projections. // 清除投影列表
     *
     * @return the operation builder // 返回操作构建器本身，支持链式调用
     */
    T clearProjections(); // 清除所有已设置的投影列，恢复返回所有列
  }

  public interface Condition<T> { // 条件接口，用于设置变异操作的条件
    /**
     * Sets the specified {@link MutationCondition} // 设置指定的变异条件
     *
     * @param condition a {@code MutationCondition} // 变异条件对象
     * @return the operation builder // 返回操作构建器本身，支持链式调用
     */
    T condition(MutationCondition condition); // 设置变异操作的条件，用于实现条件更新或删除
  }

  public interface ClearCondition<T> { // 清除条件接口，用于移除已设置的条件
    /**
     * Removes the condition. // 移除条件
     *
     * @return the operation builder // 返回操作构建器本身，支持链式调用
     */
    T clearCondition(); // 清除已设置的变异条件
  }

  public interface Values<T> { // 值接口，用于设置 Put 操作的列值
    /**
     * Adds the specified BOOLEAN value to the list of put values. // 将指定的 BOOLEAN 值添加到 put 值列表中
     *
     * @param columnName a column name of the value // 值的列名
     * @param value a BOOLEAN value to put // 要 put 的 BOOLEAN 值
     * @return the Put operation builder // 返回 Put 操作构建器本身，支持链式调用
     */
    T booleanValue(String columnName, boolean value); // 添加一个布尔类型的列值

    /**
     * Adds the specified BOOLEAN value to the list of put values. // 将指定的 BOOLEAN 值添加到 put 值列表中
     *
     * @param columnName a column name of the value // 值的列名
     * @param value a BOOLEAN value to put // 要 put 的 BOOLEAN 值，可为空
     * @return the Put operation builder // 返回 Put 操作构建器本身，支持链式调用
     */
    T booleanValue(String columnName, @Nullable Boolean value); // 添加一个可为空的布尔类型的列值

    /**
     * Adds the specified INT value to the list of put values. // 将指定的 INT 值添加到 put 值列表中
     *
     * @param columnName a column name of the value // 值的列名
     * @param value a INT value to put // 要 put 的 INT 值
     * @return the Put operation builder // 返回 Put 操作构建器本身，支持链式调用
     */
    T intValue(String columnName, int value); // 添加一个整数类型的列值

    /**
     * Adds the specified INT value to the list of put values. // 将指定的 INT 值添加到 put 值列表中
     *
     * @param columnName a column name of the value // 值的列名
     * @param value a INT value to put // 要 put 的 INT 值，可为空
     * @return the Put operation builder // 返回 Put 操作构建器本身，支持链式调用
     */
    T intValue(String columnName, @Nullable Integer value); // 添加一个可为空的整数类型的列值

    /**
     * Adds the specified BIGINT value to the list of put values. // 将指定的 BIGINT 值添加到 put 值列表中
     *
     * @param columnName a column name of the value // 值的列名
     * @param value a BIGINT value to put // 要 put 的 BIGINT 值
     * @return the Put operation builder // 返回 Put 操作构建器本身，支持链式调用
     */
    T bigIntValue(String columnName, long value); // 添加一个长整数类型的列值

    /**
     * Adds the specified BIGINT value to the list of put values. // 将指定的 BIGINT 值添加到 put 值列表中
     *
     * @param columnName a column name of the value // 值的列名
     * @param value a BIGINT value to put // 要 put 的 BIGINT 值，可为空
     * @return the Put operation builder // 返回 Put 操作构建器本身，支持链式调用
     */
    T bigIntValue(String columnName, @Nullable Long value); // 添加一个可为空的长整数类型的列值

    /**
     * Adds the specified FLOAT value to the list of put values. // 将指定的 FLOAT 值添加到 put 值列表中
     *
     * @param columnName a column name of the value // 值的列名
     * @param value a FLOAT value to put // 要 put 的 FLOAT 值
     * @return the Put operation builder // 返回 Put 操作构建器本身，支持链式调用
     */
    T floatValue(String columnName, float value); // 添加一个浮点数类型的列值

    /**
     * Adds the specified FLOAT value to the list of put values. // 将指定的 FLOAT 值添加到 put 值列表中
     *
     * @param columnName a column name of the value // 值的列名
     * @param value a FLOAT value to put // 要 put 的 FLOAT 值，可为空
     * @return the Put operation builder // 返回 Put 操作构建器本身，支持链式调用
     */
    T floatValue(String columnName, @Nullable Float value); // 添加一个可为空的浮点数类型的列值

    /**
     * Adds the specified DOUBLE value to the list of put values. // 将指定的 DOUBLE 值添加到 put 值列表中
     *
     * @param columnName a column name of the value // 值的列名
     * @param value a DOUBLE value to put // 要 put 的 DOUBLE 值
     * @return the Put operation builder // 返回 Put 操作构建器本身，支持链式调用
     */
    T doubleValue(String columnName, double value); // 添加一个双精度浮点数类型的列值

    /**
     * Adds the specified DOUBLE value to the list of put values. // 将指定的 DOUBLE 值添加到 put 值列表中
     *
     * @param columnName a column name of the value // 值的列名
     * @param value a DOUBLE value to put // 要 put 的 DOUBLE 值，可为空
     * @return the Put operation builder // 返回 Put 操作构建器本身，支持链式调用
     */
    T doubleValue(String columnName, @Nullable Double value); // 添加一个可为空的双精度浮点数类型的列值

    /**
     * Adds the specified TEXT value to the list of put values. // 将指定的 TEXT 值添加到 put 值列表中
     *
     * @param columnName a column name of the value // 值的列名
     * @param value a TEXT value to put // 要 put 的 TEXT 值
     * @return the Put operation builder // 返回 Put 操作构建器本身，支持链式调用
     */
    T textValue(String columnName, @Nullable String value); // 添加一个文本类型的列值

    /**
     * Adds the specified BLOB value as a byte array to the list of put values. // 将指定的 BLOB 值作为字节数组添加到 put 值列表中
     *
     * @param columnName a column name of the value // 值的列名
     * @param value a BLOB value to put // 要 put 的 BLOB 值
     * @return the Put operation builder // 返回 Put 操作构建器本身，支持链式调用
     */
    T blobValue(String columnName, @Nullable byte[] value); // 添加一个二进制大对象类型的列值，使用字节数组表示

    /**
     * Adds the specified BLOB value as a ByteBuffer to the list of put values. // 将指定的 BLOB 值作为 ByteBuffer 添加到 put 值列表中
     *
     * @param columnName a column name of the value // 值的列名
     * @param value a BLOB value to put // 要 put 的 BLOB 值
     * @return the Put operation builder // 返回 Put 操作构建器本身，支持链式调用
     */
    T blobValue(String columnName, @Nullable ByteBuffer value); // 添加一个二进制大对象类型的列值，使用 ByteBuffer 表示

    /**
     * Adds the specified DATE value as a LocalDate to the list of put values. // 将指定的 DATE 值作为 LocalDate 添加到 put 值列表中
     *
     * @param columnName a column name of the value // 值的列名
     * @param value a DATE value to put as LocalDate type // 要 put 的 DATE 值，使用 LocalDate 类型
     * @return the Put operation builder // 返回 Put 操作构建器本身，支持链式调用
     */
    T dateValue(String columnName, @Nullable LocalDate value); // 添加一个日期类型的列值

    /**
     * Adds the specified TIME value as a LocalTime to the list of put values. // 将指定的 TIME 值作为 LocalTime 添加到 put 值列表中
     *
     * @param columnName a column name of the value // 值的列名
     * @param value a TIME value to put as LocalTime type // 要 put 的 TIME 值，使用 LocalTime 类型
     * @return the Put operation builder // 返回 Put 操作构建器本身，支持链式调用
     */
    T timeValue(String columnName, @Nullable LocalTime value); // 添加一个时间类型的列值

    /**
     * Adds the specified TIMESTAMP value as a LocalDateTime value to the list of put values. // 将指定的 TIMESTAMP 值作为 LocalDateTime 添加到 put 值列表中
     *
     * @param columnName a column name of the value // 值的列名
     * @param value a TIMESTAMP value to put as LocalDateTime type // 要 put 的 TIMESTAMP 值，使用 LocalDateTime 类型
     * @return the Put operation builder // 返回 Put 操作构建器本身，支持链式调用
     */
    T timestampValue(String columnName, @Nullable LocalDateTime value); // 添加一个时间戳类型的列值

    /**
     * Adds the specified TIMESTAMPTZ value as an Instant to the list of put values. // 将指定的 TIMESTAMPTZ 值作为 Instant 添加到 put 值列表中
     *
     * @param columnName a column name of the value // 值的列名
     * @param value a TIMESTAMPTZ value to put as Instant type // 要 put 的 TIMESTAMPTZ 值，使用 Instant 类型
     * @return the Put operation builder // 返回 Put 操作构建器本身，支持链式调用
     */
    T timestampTZValue(String columnName, @Nullable Instant value); // 添加一个带时区时间戳类型的列值

    /**
     * Adds a column to the list of put values. // 将一个列添加到 put 值列表中
     *
     * <p>This method is primarily for internal use. Breaking changes can and will be introduced to
     * this method. Users should not depend on it. // 此方法主要用于内部使用。可能会引入破坏性更改。用户不应依赖它。
     *
     * @param column a column to put // 要 put 的列对象
     * @return the Put operation builder // 返回 Put 操作构建器本身，支持链式调用
     */
    T value(Column<?> column); // 添加一个通用的 Column 对象到 put 值列表中，主要用于内部使用
  }

  public interface ClearValues<T> { // 清除值接口，用于移除已设置的所有列值
    /**
     * Clears the list of values. // 清除值列表
     *
     * @return the operation builder // 返回操作构建器本身，支持链式调用
     */
    T clearValues(); // 清除所有已设置的列值

    /**
     * Clears the value for the given column. // 清除给定列的值
     *
     * @param columnName a column name // 列名
     * @return the operation builder // 返回操作构建器本身，支持链式调用
     */
    T clearValue(String columnName); // 清除指定列的值
  }

  public interface ImplicitPreReadEnabled<T> { // 隐式预读启用接口，用于控制 Consensus Commit 事务中的隐式预读行为
    /**
     * Disables implicit pre-read for this put operation. This is a utility method for Consensus
     * Commit. // 禁用此 put 操作的隐式预读。这是 Consensus Commit 的实用方法。
     *
     * @return the operation builder // 返回操作构建器本身，支持链式调用
     */
    T disableImplicitPreRead(); // 禁用隐式预读功能，用于优化 Consensus Commit 事务性能

    /**
     * Enables implicit pre-read for this put operation. This is a utility method for Consensus
     * Commit. // 启用此 put 操作的隐式预读。这是 Consensus Commit 的实用方法。
     *
     * @return the operation builder // 返回操作构建器本身，支持链式调用
     */
    T enableImplicitPreRead(); // 启用隐式预读功能，用于在 Consensus Commit 事务中自动读取最新值

    /**
     * Sets whether implicit pre-read is enabled or not for this put operation. This is a utility
     * method for Consensus Commit. // 设置此 put 操作是否启用隐式预读。这是 Consensus Commit 的实用方法。
     *
     * @param implicitPreReadEnabled whether implicit pre-read is enabled or not // 是否启用隐式预读
     * @return the operation builder // 返回操作构建器本身，支持链式调用
     */
    T implicitPreReadEnabled(boolean implicitPreReadEnabled); // 设置是否启用隐式预读功能
  }

  public interface InsertModeEnabled<T> { // 插入模式启用接口，用于控制 Consensus Commit 事务中的插入模式行为
    /**
     * Disables the insert mode for this put operation. This is a utility method for Consensus
     * Commit. // 禁用此 put 操作的插入模式。这是 Consensus Commit 的实用方法。
     *
     * @return the operation builder // 返回操作构建器本身，支持链式调用
     */
    T disableInsertMode(); // 禁用插入模式，用于在 Consensus Commit 事务中强制执行更新语义

    /**
     * Enables the insert mode for this put operation. This is a utility method for Consensus
     * Commit. // 启用此 put 操作的插入模式。这是 Consensus Commit 的实用方法。
     *
     * @return the operation builder // 返回操作构建器本身，支持链式调用
     */
    T enableInsertMode(); // 启用插入模式，用于在 Consensus Commit 事务中强制执行插入语义

    /**
     * Sets whether the insert mode is enabled or not for this put operation. This is a utility
     * method for Consensus Commit. // 设置此 put 操作是否启用插入模式。这是 Consensus Commit 的实用方法。
     *
     * @param insertModeEnabled whether the insert mode is enabled or not // 是否启用插入模式
     * @return the operation builder // 返回操作构建器本身，支持链式调用
     */
    T insertModeEnabled(boolean insertModeEnabled); // 设置是否启用插入模式
  }

  public interface Limit<T> { // 限制接口，用于设置扫描操作返回的结果数量限制
    /**
     * Sets the specified number of results to be returned // 设置要返回的结果数量
     *
     * @param limit the number of results to be returned // 要返回的结果数量
     * @return the scan operation builder // 返回扫描操作构建器本身，支持链式调用
     */
    T limit(int limit); // 设置扫描操作返回的最大结果数量，用于分页或限制结果集大小
  }

  public interface Ordering<T> { // 排序接口，用于设置扫描操作的排序方式
    /**
     * Sets the specified scan ordering. Ordering can only be specified with clustering keys. To
     * sort results by multiple clustering keys, call this method multiple times in the order of
     * sorting or call {@link #orderings(Collection)} or {@link #orderings(Scan.Ordering...)}. // 设置指定的扫描排序。排序只能使用聚类键指定。要按多个聚类键对结果排序，请按排序顺序多次调用此方法，或调用 {@link #orderings(Collection)} 或 {@link #orderings(Scan.Ordering...)}。
     *
     * @param ordering a scan ordering // 扫描排序方式
     * @return the scan operation builder // 返回扫描操作构建器本身，支持链式调用
     */
    T ordering(Scan.Ordering ordering); // 设置单个聚类键的排序方式（升序或降序）

    /**
     * Sets the specified scan orderings. Ordering can only be specified with clustering keys. // 设置指定的扫描排序方式。排序只能使用聚类键指定。
     *
     * @param orderings scan orderings // 扫描排序方式集合
     * @return the scan operation builder // 返回扫描操作构建器本身，支持链式调用
     */
    T orderings(Collection<Scan.Ordering> orderings); // 设置多个聚类键的排序方式

    /**
     * Sets the specified scan orderings. Ordering can only be specified with clustering keys. // 设置指定的扫描排序方式。排序只能使用聚类键指定。
     *
     * @param orderings scan orderings // 扫描排序方式数组
     * @return the scan operation builder // 返回扫描操作构建器本身，支持链式调用
     */
    T orderings(Scan.Ordering... orderings); // 使用可变参数方式设置多个聚类键的排序方式
  }

  public interface ClearOrderings<T> { // 清除排序接口，用于移除已设置的所有排序
    /**
     * Clears the list of orderings. // 清除排序列表
     *
     * @return the scan operation builder // 返回扫描操作构建器本身，支持链式调用
     */
    T clearOrderings(); // 清除所有已设置的排序方式
  }

  public interface ClusteringKeyFiltering<T> { // 聚类键过滤接口，用于设置扫描操作的聚类键范围边界
    /**
     * Sets the specified clustering key as a starting point for scan. The boundary is inclusive. // 将指定的聚类键设置为扫描的起始点。边界是包含的。
     *
     * @param clusteringKey a starting clustering key // 起始聚类键
     * @return the scan operation builder // 返回扫描操作构建器本身，支持链式调用
     */
    default T start(Key clusteringKey) { // 设置扫描的起始聚类键，默认包含边界值
      return start(clusteringKey, true); // 调用带 inclusive 参数的方法，默认为 true（包含边界）
    }

    /**
     * Sets the specified clustering key with the specified boundary as a starting point for scan. // 将指定的聚类键与指定的边界设置为扫描的起始点。
     *
     * @param clusteringKey a starting clustering key // 起始聚类键
     * @param inclusive indicates whether the boundary is inclusive or not // 指示边界是否包含
     * @return the scan operation builder // 返回扫描操作构建器本身，支持链式调用
     */
    T start(Key clusteringKey, boolean inclusive); // 设置扫描的起始聚类键，可指定是否包含边界值

    /**
     * Sets the specified clustering key as an ending point for scan. The boundary is inclusive. // 将指定的聚类键设置为扫描的结束点。边界是包含的。
     *
     * @param clusteringKey an ending clustering key // 结束聚类键
     * @return the scan operation builder // 返回扫描操作构建器本身，支持链式调用
     */
    default T end(Key clusteringKey) { // 设置扫描的结束聚类键，默认包含边界值
      return end(clusteringKey, true); // 调用带 inclusive 参数的方法，默认为 true（包含边界）
    }

    /**
     * Sets the specified clustering key with the specified boundary as an ending point for scan. // 将指定的聚类键与指定的边界设置为扫描的结束点。
     *
     * @param clusteringKey an ending clustering key // 结束聚类键
     * @param inclusive indicates whether the boundary is inclusive or not // 指示边界是否包含
     * @return the scan operation builder // 返回扫描操作构建器本身，支持链式调用
     */
    T end(Key clusteringKey, boolean inclusive); // 设置扫描的结束聚类键，可指定是否包含边界值
  }

  public interface ClearBoundaries<T> { // 清除边界接口，用于移除已设置的扫描边界
    /**
     * Removes the scan starting boundary. // 移除扫描起始边界
     *
     * @return the scan operation builder // 返回扫描操作构建器本身，支持链式调用
     */
    T clearStart(); // 清除已设置的扫描起始边界

    /**
     * Removes the scan ending boundary. // 移除扫描结束边界
     *
     * @return the scan operation builder // 返回扫描操作构建器本身，支持链式调用
     */
    T clearEnd(); // 清除已设置的扫描结束边界
  }

  public interface All<T> { // 全部接口，用于指定扫描操作返回数据库中的所有条目
    /**
     * Specifies the Scan operation will retrieve all the entries of the database. // 指定扫描操作将检索数据库中的所有条目。
     *
     * @return the scan operation builder // 返回扫描操作构建器本身，支持链式调用
     */
    T all(); // 指定扫描操作返回所有数据，不应用任何过滤条件
  }

  public interface IndexKey<T> { // 索引键接口，用于使用索引键构建操作
    /**
     * Constructs the operation with the specified index {@link Key}. // 使用指定的索引键构建操作
     *
     * @param indexKey an index {@code Key} // 索引键
     * @return the operation builder // 返回操作构建器本身，支持链式调用
     */
    T indexKey(Key indexKey); // 设置操作的索引键，用于通过索引进行高效查询
  }

  public interface Where<T> { // Where 条件接口，用于添加条件表达式
    /**
     * Appends the specified condition. // 追加指定的条件
     *
     * @param condition a condition // 条件表达式
     * @return the operation builder // 返回操作构建器本身，支持链式调用
     */
    T where(ConditionalExpression condition); // 添加一个条件表达式到查询中
  }

  public interface WhereAnd<T> { // Where And 条件接口，用于添加 OR 条件集的 AND 组合
    /**
     * Appends the specified set of or-wise conditions. // 追加指定的 OR 条件集
     *
     * @param orConditionSet a set of or-wise conditions // OR 条件集
     * @return the operation builder // 返回操作构建器本身，支持链式调用
     */
    T where(OrConditionSet orConditionSet); // 添加一个 OR 条件集到查询中

    /**
     * Appends the specified sets of or-wise condition set. // 追加指定的 OR 条件集集合
     *
     * @param orConditionSets sets of or-wise condition set // OR 条件集集合
     * @return the operation builder // 返回操作构建器本身，支持链式调用
     */
    T whereAnd(Set<OrConditionSet> orConditionSets); // 添加多个 OR 条件集的 AND 组合到查询中
  }

  public interface WhereOr<T> { // Where Or 条件接口，用于添加 AND 条件集的 OR 组合
    /**
     * Appends the specified set of and-wise conditions. // 追加指定的 AND 条件集
     *
     * @param andConditionSet a set of and-wise conditions // AND 条件集
     * @return the operation builder // 返回操作构建器本身，支持链式调用
     */
    T where(AndConditionSet andConditionSet); // 添加一个 AND 条件集到查询中

    /**
     * Appends the specified sets of and-wise condition set. // 追加指定的 AND 条件集集合
     *
     * @param andConditionSets sets of and-wise condition set // AND 条件集集合
     * @return the operation builder // 返回操作构建器本身，支持链式调用
     */
    T whereOr(Set<AndConditionSet> andConditionSets); // 添加多个 AND 条件集的 OR 组合到查询中
  }

  public interface And<T> { // And 条件接口，用于追加 AND 条件
    /**
     * Appends the specified condition. // 追加指定的条件
     *
     * @param condition a condition // 条件表达式
     * @return the operation builder // 返回操作构建器本身，支持链式调用
     */
    T and(ConditionalExpression condition); // 添加一个 AND 条件表达式到查询中

    /**
     * Appends the specified set of or-wise conditions. // 追加指定的 OR 条件集
     *
     * @param conditions a set of conditions // 条件集
     * @return the operation builder // 返回操作构建器本身，支持链式调用
     */
    T and(OrConditionSet conditions); // 添加一个 OR 条件集作为 AND 条件
  }

  public interface Or<T> { // Or 条件接口，用于追加 OR 条件
    /**
     * Appends the specified condition. // 追加指定的条件
     *
     * @param condition a condition // 条件表达式
     * @return the operation builder // 返回操作构建器本身，支持链式调用
     */
    T or(ConditionalExpression condition); // 添加一个 OR 条件表达式到查询中

    /**
     * Appends the specified set of and-wise conditions. // 追加指定的 AND 条件集
     *
     * @param conditions a set of conditions // 条件集
     * @return the operation builder // 返回操作构建器本身，支持链式调用
     */
    T or(AndConditionSet conditions); // 添加一个 AND 条件集作为 OR 条件
  }

  public interface ClearConditions<T> { // 清除条件接口，用于移除所有已设置的条件
    /**
     * Clears all conditions. // 清除所有条件
     *
     * @return the scan operation builder // 返回扫描操作构建器本身，支持链式调用
     */
    T clearConditions(); // 清除所有已设置的条件表达式
  }

  public interface Attribute<T> { // 属性接口，用于添加操作属性
    /**
     * Adds the specified attribute. // 添加指定的属性
     *
     * @param name the name of the attribute // 属性名称
     * @param value the value of the attribute // 属性值
     * @return the operation builder // 返回操作构建器本身，支持链式调用
     */
    T attribute(String name, String value); // 添加单个属性键值对

    /**
     * Adds the specified attributes. // 添加指定的属性
     *
     * @param attributes the attributes to add // 要添加的属性映射
     * @return the operation builder // 返回操作构建器本身，支持链式调用
     */
    T attributes(Map<String, String> attributes); // 添加多个属性键值对
  }

  public interface ClearAttribute<T> { // 清除属性接口，用于移除已设置的属性
    /**
     * Clears all attributes. // 清除所有属性
     *
     * @return the operation builder // 返回操作构建器本身，支持链式调用
     */
    T clearAttributes(); // 清除所有已设置的属性

    /**
     * Clears the attribute with the specified name. // 清除指定名称的属性
     *
     * @param name the name of the attribute // 属性名称
     * @return the operation builder // 返回操作构建器本身，支持链式调用
     */
    T clearAttribute(String name); // 清除指定名称的属性
  }

  public interface AbacReadTagAttribute<T> { // ABAC 读标签属性接口，用于添加基于属性的访问控制的读标签
    /**
     * Adds a read tag attribute for the specified policy. This is a utility method for
     * attribute-based access control. // 为指定策略添加读标签属性。这是基于属性的访问控制的实用方法。
     *
     * @param policyName the policy name // 策略名称
     * @param readTag the read tag // 读标签
     * @return the operation builder // 返回操作构建器本身，支持链式调用
     */
    T readTag(String policyName, String readTag); // 为指定策略添加读标签，用于 ABAC 访问控制
  }

  public interface AbacWriteTagAttribute<T> { // ABAC 写标签属性接口，用于添加基于属性的访问控制的写标签
    /**
     * Adds a write tag attribute for the specified policy. This is a utility method for
     * attribute-based access control. // 为指定策略添加写标签属性。这是基于属性的访问控制的实用方法。
     *
     * @param policyName the policy name // 策略名称
     * @param writeTag the write tag // 写标签
     * @return the operation builder // 返回操作构建器本身，支持链式调用
     */
    T writeTag(String policyName, String writeTag); // 为指定策略添加写标签，用于 ABAC 访问控制
  }

  public interface ClearAbacReadTagAttribute<T> { // 清除 ABAC 读标签属性接口
    /**
     * Clear the read tag attribute for the specified policy. This is a utility method for
     * attribute-based access control. // 清除指定策略的读标签属性。这是基于属性的访问控制的实用方法。
     *
     * @param policyName the policy name // 策略名称
     * @return the operation builder // 返回操作构建器本身，支持链式调用
     */
    T clearReadTag(String policyName); // 清除指定策略的读标签

    /**
     * Clear all read tags. This is a utility method for attribute-based access control. // 清除所有读标签。这是基于属性的访问控制的实用方法。
     *
     * @return the operation builder // 返回操作构建器本身，支持链式调用
     */
    T clearReadTags(); // 清除所有读标签
  }

  public interface ClearAbacWriteTagAttribute<T> { // 清除 ABAC 写标签属性接口
    /**
     * Clear the write tag attribute for the specified policy. This is a utility method for
     * attribute-based access control. // 清除指定策略的写标签属性。这是基于属性的访问控制的实用方法。
     *
     * @param policyName the policy name // 策略名称
     * @return the operation builder // 返回操作构建器本身，支持链式调用
     */
    T clearWriteTag(String policyName); // 清除指定策略的写标签

    /**
     * Clear all write tags. This is a utility method for attribute-based access control. // 清除所有写标签。这是基于属性的访问控制的实用方法。
     *
     * @return the operation builder // 返回操作构建器本身，支持链式调用
     */
    T clearWriteTags(); // 清除所有写标签
  }

  public abstract static class TableBuilder<T> implements Table<T> { // 表构建器抽象类，实现了 Table 接口，用于在已知命名空间的情况下构建操作
    final String namespace; // 命名空间名称，在构建器创建时确定，不可变

    public TableBuilder(String namespace) { // 表构建器构造函数
      this.namespace = namespace; // 初始化命名空间名称
    }
  }

  public abstract static class PartitionKeyBuilder<T> implements PartitionKey<T> { // 分区键构建器抽象类，实现了 PartitionKey 接口，用于在已知命名空间和表名的情况下构建操作
    @Nullable final String namespaceName; // 命名空间名称，可为空，在构建器创建时确定，不可变
    final String tableName; // 表名称，在构建器创建时确定，不可变

    public PartitionKeyBuilder(@Nullable String namespaceName, String tableName) { // 分区键构建器构造函数
      this.namespaceName = namespaceName; // 初始化命名空间名称
      this.tableName = tableName; // 初始化表名称
    }
  }

  public abstract static class Buildable<T> { // 可构建抽象类，定义了构建操作所需的基本状态和构建方法
    @Nullable String namespaceName; // 命名空间名称，可为空，在操作构建过程中设置
    String tableName; // 表名称，在操作构建过程中设置
    Key partitionKey; // 分区键，在操作构建过程中设置

    public Buildable(@Nullable String namespaceName, String tableName, Key partitionKey) { // 可构建类构造函数
      this.namespaceName = namespaceName; // 初始化命名空间名称
      this.tableName = tableName; // 初始化表名称
      this.partitionKey = partitionKey; // 初始化分区键
    }

    public abstract T build(); // 抽象构建方法，由子类实现具体的操作对象构建逻辑
  }
}