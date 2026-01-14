package com.scalar.db.storage.cosmos;

import static com.google.common.base.Preconditions.checkNotNull;

import com.azure.cosmos.models.FeedResponse;
import com.scalar.db.api.Result;
import com.scalar.db.common.AbstractScanner;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nonnull;
import javax.annotation.concurrent.NotThreadSafe;

@NotThreadSafe // 标记此类不是线程安全的，用于 Cosmos DB 查询扫描器实现
public final class ScannerImpl extends AbstractScanner { // Cosmos DB 的扫描器实现类，继承自抽象扫描器，用于分页遍历查询结果

  private final ResultInterpreter resultInterpreter; // 结果解释器，负责将 Cosmos DB 的 Record 对象转换为 ScalarDB 的 Result 对象
  private Iterator<FeedResponse<Record>> recordsPages; // 分页响应迭代器，用于遍历 Cosmos DB 返回的多个分页结果
  private Iterator<Record> currentPageRecords; // 当前页面的记录迭代器，用于遍历当前分页中的具体记录

  /**
   * Create a Scanner for Cosmos DB query operations // 为 Cosmos DB 查询操作创建扫描器
   *
   * @param recordsPages an iterator over the pages {@code FeedResponse<Record>}, each containing // 分页响应迭代器，每个响应包含一组记录
   *     records. // 记录
   * @param resultInterpreter to interpret the result // 用于解释和转换结果
   */
  @SuppressFBWarnings("EI_EXPOSE_REP2") // 抑制 FindBugs 警告，允许直接暴露可变的外部引用
  public ScannerImpl( // 构造函数，初始化 Cosmos DB 扫描器
      Iterator<FeedResponse<Record>> recordsPages, ResultInterpreter resultInterpreter) { // 参数：分页响应迭代器和结果解释器
    this.recordsPages = checkNotNull(recordsPages); // 初始化分页响应迭代器，使用 checkNotNull 确保非空
    this.currentPageRecords = Collections.emptyIterator(); // 初始化当前页面记录迭代器为空迭代器
    this.resultInterpreter = checkNotNull(resultInterpreter); // 初始化结果解释器，使用 checkNotNull 确保非空
  }

  @Override // 重写父类方法
  @Nonnull // 标注返回值不为空
  public Optional<Result> one() { // 获取下一个查询结果，返回 Optional 包装的 Result 对象
    while (currentPageRecords.hasNext() || recordsPages.hasNext()) { // 循环遍历，直到当前页和所有分页都没有记录
      // Return the next record of the current page if there is one // 如果当前页有记录，则返回下一条记录
      if (currentPageRecords.hasNext()) { // 检查当前页是否还有记录
        Record currentRecord = currentPageRecords.next(); // 获取当前页的下一条记录
        return Optional.of(resultInterpreter.interpret(currentRecord)); // 使用结果解释器将记录转换为 Result 对象并返回
      } else { // 否则，即当前页没有记录了
        // Otherwise, advance to the next page // 需要切换到下一页
        currentPageRecords = recordsPages.next().getResults().iterator(); // 获取下一页的分页响应，并提取其中的记录迭代器
      }
    }
    // There is no records left // 没有更多记录了
    return Optional.empty(); // 返回空的 Optional 对象，表示没有更多结果
  }

  @Override // 重写父类方法
  @Nonnull // 标注返回值不为空
  public List<Result> all() { // 获取所有剩余的查询结果，返回 Result 列表
    List<Result> ret = new ArrayList<>(); // 创建结果列表用于存储所有记录
    // Consume the remaining records of the current page // 消费当前页面的剩余记录
    currentPageRecords.forEachRemaining(record -> ret.add(resultInterpreter.interpret(record))); // 遍历当前页的每条记录，转换后添加到结果列表

    // Consume all the records of the remaining pages // 消费所有剩余页面的记录
    recordsPages.forEachRemaining( // 遍历所有剩余的分页
        page -> page.getResults().forEach(record -> ret.add(resultInterpreter.interpret(record)))); // 对每个分页的所有记录进行转换并添加到结果列表

    // Set to empty iterator to release the records from the memory // 设置为空迭代器以释放内存中的记录
    currentPageRecords = Collections.emptyIterator(); // 将当前页记录迭代器设置为空迭代器，帮助 GC 回收
    recordsPages = Collections.emptyIterator(); // 将分页响应迭代器设置为空迭代器，帮助 GC 回收

    return ret; // 返回包含所有结果记录的列表
  }

  @Override // 重写父类方法
  public void close() {} // 关闭扫描器，释放资源（当前实现为空，因为使用迭代器模式，资源会自动释放）
}
