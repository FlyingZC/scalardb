package com.scalar.db.storage.objectstorage; // 定义包名，表示该类属于 ObjectStorage 存储模块

import com.scalar.db.api.Result; // 导入 Result 接口，用于表示查询结果
import com.scalar.db.common.AbstractScanner; // 导入抽象扫描器基类，ScannerImpl 继承此类
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings; // 导入 FindBugs 注解，用于抑制特定警告
import java.io.IOException; // 导入 IO 异常类，用于关闭资源时可能抛出的异常
import java.util.ArrayList; // 导入 ArrayList，用于存储多个查询结果
import java.util.Iterator; // 导入 Iterator 接口，用于遍历 ObjectStorageRecord 对象
import java.util.List; // 导入 List 接口，用于返回结果列表
import java.util.Optional; // 导入 Optional 类，用于包装可能为空的查询结果
import javax.annotation.Nonnull; // 导入 Nonnull 注解，表示返回值不为空
import javax.annotation.concurrent.NotThreadSafe; // 导入 NotThreadSafe 注解，表示该类不是线程安全的

@NotThreadSafe // 标注该类不是线程安全的，多线程环境下需要外部同步
public class ScannerImpl extends AbstractScanner { // ScannerImpl 类，继承 AbstractScanner，是 ObjectStorage 存储的具体扫描器实现，负责遍历和解释对象存储中的记录
  private final Iterator<ObjectStorageRecord> recordIterator; // 记录迭代器，用于遍历从对象存储中获取的 ObjectStorageRecord 对象
  private final ResultInterpreter resultInterpreter; // 结果解释器，负责将 ObjectStorageRecord 转换为 Result 对象
  private final int recordCountLimit; // 记录数量限制，控制扫描器最多返回的记录数，0 表示无限制

  private int recordCount; // 当前已扫描的记录数计数器，用于追踪已返回的记录数量

  @SuppressFBWarnings("EI_EXPOSE_REP2") // 抑制 FindBugs 警告，表示有意将可变对象引用暴露给外部
  public ScannerImpl( // 构造函数，初始化 ScannerImpl 实例，设置记录迭代器、结果解释器和记录数量限制
      Iterator<ObjectStorageRecord> recordIterator, // 参数：记录迭代器，用于遍历对象存储记录
      ResultInterpreter resultInterpreter, // 参数：结果解释器，用于将记录转换为 Result 对象
      int recordCountLimit) { // 参数：记录数量限制，控制最多返回的记录数
    this.recordIterator = recordIterator; // 将传入的记录迭代器赋值给成员变量
    this.resultInterpreter = resultInterpreter; // 将传入的结果解释器赋值给成员变量
    this.recordCountLimit = recordCountLimit; // 将传入的记录数量限制赋值给成员变量
    this.recordCount = 0; // 初始化记录计数器为 0
  }

  @Override // 重写父类 AbstractScanner 的 one 方法，用于获取单个查询结果
  @Nonnull // 注解表示返回值不为 null
  public Optional<Result> one() { // one 方法，返回下一个查询结果的 Optional 包装对象，如果没有更多结果则返回 Optional.empty()
    if (!recordIterator.hasNext()) { // 检查记录迭代器是否还有下一个元素
      return Optional.empty(); // 如果没有更多记录，返回空的 Optional 对象
    }
    if (recordCountLimit != 0 && recordCount >= recordCountLimit) { // 检查是否设置了记录数量限制且已达到限制
      return Optional.empty(); // 如果已达到记录数量限制，返回空的 Optional 对象
    }
    recordCount++; // 增加记录计数器，表示已处理一条记录
    return Optional.of(resultInterpreter.interpret(recordIterator.next())); // 获取下一条记录并通过结果解释器转换为 Result 对象，包装在 Optional 中返回
  }

  @Override // 重写父类 AbstractScanner 的 all 方法，用于获取所有查询结果
  @Nonnull // 注解表示返回值不为 null
  public List<Result> all() { // all 方法，返回所有剩余查询结果的列表
    List<Result> results = new ArrayList<>(); // 创建 ArrayList 用于存储所有查询结果
    Optional<Result> result; // 声明 Optional 变量用于存储单次 one() 方法的返回值
    while ((result = one()).isPresent()) { // 循环调用 one() 方法，直到返回空的 Optional
      results.add(result.get()); // 如果 one() 返回了结果，将其添加到结果列表中
    }
    return results; // 返回包含所有查询结果的列表
  }

  @Override // 重写父类 AbstractScanner 的 close 方法，用于关闭扫描器并释放资源
  public void close() throws IOException {} // close 方法，当前实现为空，因为 ScannerImpl 不持有需要显式关闭的资源（如文件句柄或网络连接）
}
