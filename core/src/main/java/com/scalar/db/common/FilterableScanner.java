package com.scalar.db.common;

import com.scalar.db.api.Result;
import com.scalar.db.api.Scan;
import com.scalar.db.api.Scanner;
import com.scalar.db.api.Selection;
import com.scalar.db.api.Selection.Conjunction;
import com.scalar.db.exception.storage.ExecutionException;
import com.scalar.db.util.ScalarDbUtils;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import javax.annotation.Nullable;
import javax.annotation.concurrent.NotThreadSafe;

@NotThreadSafe
public class FilterableScanner extends AbstractScanner { // 可过滤的扫描器实现类，用于在扫描结果上应用投影和过滤条件，继承自抽象扫描器，非线程安全

  private final Scanner scanner; // 底层扫描器对象，负责实际从存储中读取数据
  private final List<String> projections; // 投影列名列表，用于从结果中只选择指定的列
  private final Set<Conjunction> conjunctions; // 过滤条件集合，使用AND逻辑连接的多个条件，用于筛选结果
  @Nullable private Integer left = null; // 剩余可返回的记录数限制，用于实现分页查询的limit功能，可为null表示无限制

  public FilterableScanner(Selection selection, Scanner scanner) { // 构造函数，初始化过滤扫描器，接收选择条件和底层扫描器
    this.scanner = scanner; // 保存底层扫描器引用
    this.projections = selection.getProjections(); // 从选择条件中获取投影列列表
    this.conjunctions = selection.getConjunctions(); // 从选择条件中获取过滤条件集合
    if (selection instanceof Scan) { // 如果选择条件是扫描操作（Scan类型）
      Scan scan = (Scan) selection; // 将选择条件转换为Scan类型
      this.left = scan.getLimit() > 0 ? scan.getLimit() : null; // 如果设置了limit且大于0，则初始化剩余记录数，否则为null表示无限制
    }
  }

  @SuppressFBWarnings("DLS_DEAD_LOCAL_STORE")
  @Override
  public Optional<Result> one() throws ExecutionException { // 获取下一个符合过滤条件的结果，返回Optional包装的结果对象
    if (left != null && left == 0) { // 如果设置了limit限制且剩余记录数为0
      return Optional.empty(); // 返回空Optional表示没有更多结果
    }
    while (true) { // 无限循环，持续从底层扫描器获取结果直到找到匹配项或耗尽
      Optional<Result> one = scanner.one(); // 从底层扫描器获取下一个结果
      if (one.isPresent()) { // 如果存在结果
        if (ScalarDbUtils.columnsMatchAnyOfConjunctions(one.get().getColumns(), conjunctions)) { // 检查结果的列是否匹配任一过滤条件
          if (left != null) { // 如果设置了limit限制
            left--; // 剩余记录数减1
          }
          return Optional.of(new ProjectedResult(one.get(), projections)); // 返回应用了投影的结果
        }
      } else { // 如果底层扫描器没有更多结果
        return Optional.empty(); // 返回空Optional
      }
    }
  }

  @Override
  public List<Result> all() throws ExecutionException { // 获取所有符合过滤条件的结果列表
    List<Result> ret = new ArrayList<>(); // 创建结果列表用于存储所有匹配的结果
    while (true) { // 无限循环，持续获取结果直到耗尽
      Optional<Result> one = one(); // 调用one方法获取下一个结果
      if (!one.isPresent()) { // 如果没有更多结果
        break; // 退出循环
      }
      ret.add(one.get()); // 将结果添加到返回列表中
    }
    return ret; // 返回所有匹配的结果列表
  }

  @Override
  public void close() throws IOException { // 关闭扫描器，释放资源
    scanner.close(); // 关闭底层扫描器
  }
}
