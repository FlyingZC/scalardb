package com.scalar.db.transaction.consensuscommit; // 声明包名，属于consensuscommit共识提交事务模块

import static com.google.common.base.Preconditions.checkNotNull; // 导入Google Guava库的静态方法，用于参数非空校验

import com.scalar.db.api.Result; // 导入ScalarDB核心API中的Result接口，表示查询结果
import com.scalar.db.api.TransactionState; // 导入事务状态枚举，表示事务的各种状态（已提交、已中止等）
import com.scalar.db.common.AbstractResult; // 导入抽象结果类，作为Result接口的基础实现
import com.scalar.db.io.Column; // 导入列接口，表示数据表中的列
import com.scalar.db.io.IntColumn; // 导入整数列类，用于处理整数类型的列值
import com.scalar.db.io.Key; // 导入键类，表示分区键或聚簇键
import com.scalar.db.io.TextColumn; // 导入文本列类，用于处理字符串类型的列值
import java.nio.ByteBuffer; // 导入Java NIO的ByteBuffer类，用于处理二进制数据
import java.time.Instant; // 导入时间戳类，表示带时区的时间点
import java.time.LocalDate; // 导入本地日期类，表示不带时区的日期
import java.time.LocalDateTime; // 导入本地日期时间类，表示不带时区的日期时间
import java.time.LocalTime; // 导入本地时间类，表示不带时区的时间
import java.util.Map; // 导入Map接口，用于存储键值对集合
import java.util.Optional; // 导入Optional类，用于包装可能为null的值
import java.util.Set; // 导入Set接口，用于存储不重复元素集合
import javax.annotation.Nullable; // 导入可空注解，标记可能返回null的方法
import javax.annotation.concurrent.Immutable; // 导入不可变注解，标记此类为线程安全的不可变类

@Immutable // 标记此类为不可变类，确保线程安全，实例创建后状态不可修改
public class TransactionResult extends AbstractResult { // 声明事务结果类，继承自抽象结果类，用于包装共识提交事务中的查询结果，提供事务元数据访问功能
  private final Result result; // 声明被包装的原始Result对象，存储底层数据库查询结果，final修饰确保引用不可变

  public TransactionResult(Result result) { // 构造函数，接收原始Result对象进行包装，创建事务结果实例
    // assume that all the columns are projected to the result // 假设所有列都已投影到结果中，即结果包含所有必要的列数据
    this.result = checkNotNull(result); // 调用Google Guava的checkNotNull方法校验result参数非空，确保result不为null，否则抛出NullPointerException
  }

  /** @deprecated As of release 3.8.0. Will be removed in release 5.0.0 */ // 标记方法为已废弃，从3.8.0版本开始弃用，计划在5.0.0版本移除
  @Deprecated // Java废弃注解，提示开发者此方法已过时
  @Override // 重写父类AbstractResult的方法
  public Optional<Key> getPartitionKey() { // 获取分区键的方法，返回Optional包装的Key对象，表示数据表的主键分区部分
    return result.getPartitionKey(); // 委托调用底层result对象的getPartitionKey方法，获取分区键信息
  }

  /** @deprecated As of release 3.8.0. Will be removed in release 5.0.0 */ // 标记方法为已废弃，从3.8.0版本开始弃用，计划在5.0.0版本移除
  @Deprecated // Java废弃注解，提示开发者此方法已过时
  @Override // 重写父类AbstractResult的方法
  public Optional<Key> getClusteringKey() { // 获取聚簇键的方法，返回Optional包装的Key对象，表示数据表的排序键
    return result.getClusteringKey(); // 委托调用底层result对象的getClusteringKey方法，获取聚簇键信息
  }

  @Override // 重写父类AbstractResult的方法
  public boolean isNull(String columnName) { // 判断指定列值是否为null的方法，参数为列名字符串，返回布尔值表示是否为空
    return result.isNull(columnName); // 委托调用底层result对象的isNull方法，检查指定列的值是否为空
  }

  @Override // 重写父类AbstractResult的方法
  public boolean getBoolean(String columnName) { // 获取布尔类型列值的方法，参数为列名字符串，返回布尔值
    return result.getBoolean(columnName); // 委托调用底层result对象的getBoolean方法，获取指定列的布尔值
  }

  @Override // 重写父类AbstractResult的方法
  public int getInt(String columnName) { // 获取整数类型列值的方法，参数为列名字符串，返回整数值
    return result.getInt(columnName); // 委托调用底层result对象的getInt方法，获取指定列的整数值
  }

  @Override // 重写父类AbstractResult的方法
  public long getBigInt(String columnName) { // 获取长整型列值的方法，参数为列名字符串，返回长整数值
    return result.getBigInt(columnName); // 委托调用底层result对象的getBigInt方法，获取指定列的长整数值
  }

  @Override // 重写父类AbstractResult的方法
  public float getFloat(String columnName) { // 获取浮点类型列值的方法，参数为列名字符串，返回浮点数值
    return result.getFloat(columnName); // 委托调用底层result对象的getFloat方法，获取指定列的浮点数值
  }

  @Override // 重写父类AbstractResult的方法
  public double getDouble(String columnName) { // 获取双精度浮点类型列值的方法，参数为列名字符串，返回双精度浮点数值
    return result.getDouble(columnName); // 委托调用底层result对象的getDouble方法，获取指定列的双精度浮点数值
  }

  @Nullable // 标记方法可能返回null值
  @Override // 重写父类AbstractResult的方法
  public String getText(String columnName) { // 获取文本类型列值的方法，参数为列名字符串，返回字符串值，可能为null
    return result.getText(columnName); // 委托调用底层result对象的getText方法，获取指定列的文本值
  }

  @Nullable // 标记方法可能返回null值
  @Override // 重写父类AbstractResult的方法
  public ByteBuffer getBlobAsByteBuffer(String columnName) { // 获取二进制大对象列值的方法，参数为列名字符串，返回ByteBuffer对象，可能为null
    return result.getBlobAsByteBuffer(columnName); // 委托调用底层result对象的getBlobAsByteBuffer方法，获取指定列的二进制数据
  }

  @Nullable // 标记方法可能返回null值
  @Override // 重写父类AbstractResult的方法
  public byte[] getBlobAsBytes(String columnName) { // 获取二进制大对象列值的方法，参数为列名字符串，返回字节数组，可能为null
    return result.getBlobAsBytes(columnName); // 委托调用底层result对象的getBlobAsBytes方法，获取指定列的字节数组
  }

  @Nullable // 标记方法可能返回null值
  @Override // 重写父类AbstractResult的方法
  public LocalDate getDate(String columnName) { // 获取日期类型列值的方法，参数为列名字符串，返回LocalDate对象，可能为null
    return result.getDate(columnName); // 委托调用底层result对象的getDate方法，获取指定列的日期值
  }

  @Nullable // 标记方法可能返回null值
  @Override // 重写父类AbstractResult的方法
  public LocalTime getTime(String columnName) { // 获取时间类型列值的方法，参数为列名字符串，返回LocalTime对象，可能为null
    return result.getTime(columnName); // 委托调用底层result对象的getTime方法，获取指定列的时间值
  }

  @Nullable // 标记方法可能返回null值
  @Override // 重写父类AbstractResult的方法
  public LocalDateTime getTimestamp(String columnName) { // 获取时间戳类型列值的方法，参数为列名字符串，返回LocalDateTime对象，可能为null
    return result.getTimestamp(columnName); // 委托调用底层result对象的getTimestamp方法，获取指定列的时间戳值
  }

  @Nullable // 标记方法可能返回null值
  @Override // 重写父类AbstractResult的方法
  public Instant getTimestampTZ(String columnName) { // 获取带时区时间戳类型列值的方法，参数为列名字符串，返回Instant对象，可能为null
    return result.getTimestampTZ(columnName); // 委托调用底层result对象的getTimestampTZ方法，获取指定列的带时区时间戳值
  }

  @Nullable // 标记方法可能返回null值
  @Override // 重写父类AbstractResult的方法
  public Object getAsObject(String columnName) { // 获取列值并转换为Object对象的方法，参数为列名字符串，返回通用Object对象，可能为null
    return result.getAsObject(columnName); // 委托调用底层result对象的getAsObject方法，获取指定列的对象表示
  }

  @Override // 重写父类AbstractResult的方法
  public boolean contains(String columnName) { // 判断结果中是否包含指定列的方法，参数为列名字符串，返回布尔值表示是否包含
    return result.contains(columnName); // 委托调用底层result对象的contains方法，检查结果中是否包含指定列
  }

  @Override // 重写父类AbstractResult的方法
  public Set<String> getContainedColumnNames() { // 获取结果中包含的所有列名集合的方法，返回Set集合包含所有列名
    return result.getContainedColumnNames(); // 委托调用底层result对象的getContainedColumnNames方法，获取所有包含的列名
  }

  @Override // 重写父类AbstractResult的方法
  public Map<String, Column<?>> getColumns() { // 获取所有列及其值的映射的方法，返回Map对象，键为列名，值为列对象
    return result.getColumns(); // 委托调用底层result对象的getColumns方法，获取所有列的映射关系
  }

  @Nullable // 标记方法可能返回null值
  public String getId() { // 获取事务ID的方法，返回字符串类型的事务唯一标识符，可能为null
    return getText(Attribute.ID); // 调用getText方法获取Attribute.ID属性对应的文本值，即事务ID
  }

  public TransactionState getState() { // 获取事务状态的方法，返回TransactionState枚举对象，表示当前事务的状态
    if (isNull(Attribute.STATE)) { // 检查STATE属性列是否为null，判断是否存在事务状态信息
      // To handle existing databases that do not have transaction metadata, the record is deemed as // 为了处理没有事务元数据的现有数据库，如果状态为NULL，则认为记录已提交
      // committed if the state is NULL. // 这是为了向后兼容，处理旧版本数据中可能缺失事务元数据的情况
      return TransactionState.COMMITTED; // 返回已提交状态，表示该记录被视为已提交状态
    }
    return TransactionState.getInstance(getInt(Attribute.STATE)); // 调用TransactionState的getInstance方法，根据STATE列的整数值获取对应的事务状态枚举
  }

  public int getVersion() { // 获取事务版本号的方法，返回整数值，表示事务的版本号，用于乐观并发控制
    return getInt(Attribute.VERSION); // 调用getInt方法获取Attribute.VERSION属性对应的整数值，即事务版本号
  }

  public long getPreparedAt() { // 获取事务准备阶段的时间戳的方法，返回长整数值，表示事务进入准备状态的时间
    return getBigInt(Attribute.PREPARED_AT); // 调用getBigInt方法获取Attribute.PREPARED_AT属性对应的长整数值，即准备时间戳
  }

  public long getCommittedAt() { // 获取事务提交阶段的时间戳的方法，返回长整数值，表示事务完成提交的时间
    return getBigInt(Attribute.COMMITTED_AT); // 调用getBigInt方法获取Attribute.COMMITTED_AT属性对应的长整数值，即提交时间戳
  }

  public boolean isCommitted() { // 判断事务是否已提交的方法，返回布尔值，表示当前事务状态是否为已提交
    return getState().equals(TransactionState.COMMITTED); // 调用getState方法获取当前状态，判断是否等于COMMITTED枚举值
  }

  public boolean isDeemedAsCommitted() { // 判断记录是否被视为已提交的方法，返回布尔值，用于处理没有事务元数据的旧记录
    return getId() == null; // 检查事务ID是否为null，如果为null表示该记录没有事务元数据，被视为已提交状态
  }

  public boolean isMergedResult() { // 判断是否为合并结果的方法，返回布尔值，表示当前结果是否由多个结果合并而成
    return result instanceof MergedResult; // 使用instanceof操作符检查result对象是否为MergedResult类的实例
  }

  public boolean hasBeforeImage() { // 判断记录是否包含前置镜像的方法，返回布尔值，用于确定是否存在修改前的数据快照
    // We need to check not only before_id but also before_version to determine if the record has // 我们需要不仅检查before_id还要检查before_version来确定记录是否有前置镜像
    // the before image or not since we set before_version to 0 for the prepared record when // 因为在更新被视为提交状态的记录时，我们将准备记录的before_version设置为0
    // updating the record deemed as the committed state (cf. PrepareMutationComposer). // 参见PrepareMutationComposer类的实现说明
    return !getBeforeIdColumn().hasNullValue() || !getBeforeVersionColumn().hasNullValue(); // 检查before_id列或before_version列是否有非空值，只要有一个非空就认为有前置镜像
  }

  private TextColumn getBeforeIdColumn() { // 获取前置ID列的私有方法，返回TextColumn对象，表示before_id列的数据
    return (TextColumn) result.getColumns().get(Attribute.BEFORE_ID); // 从result的列映射中获取BEFORE_ID属性对应的列，并强制转换为TextColumn类型
  }

  private IntColumn getBeforeVersionColumn() { // 获取前置版本号列的私有方法，返回IntColumn对象，表示before_version列的数据
    return (IntColumn) result.getColumns().get(Attribute.BEFORE_VERSION); // 从result的列映射中获取BEFORE_VERSION属性对应的列，并强制转换为IntColumn类型
  }
}