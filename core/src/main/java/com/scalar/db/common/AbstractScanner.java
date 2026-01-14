package com.scalar.db.common;

import com.google.errorprone.annotations.concurrent.LazyInit;
import com.scalar.db.api.Result;
import com.scalar.db.api.Scanner;
import com.scalar.db.exception.storage.ExecutionException;
import java.util.Iterator;
import java.util.NoSuchElementException;
import java.util.Objects;
import javax.annotation.Nonnull;
import javax.annotation.concurrent.NotThreadSafe;

public abstract class AbstractScanner implements Scanner { // 抽象扫描器基类，为 ScalarDB 框架提供 Scanner 接口的通用实现，负责将扫描操作转换为标准的 Java Iterator 迭代器模式，支持延迟初始化和单次遍历

  @LazyInit private ScannerIterator scannerIterator; // 延迟初始化的扫描器迭代器实例，使用 @LazyInit 注解确保在首次调用 iterator() 方法时才创建，避免不必要的资源消耗

  @Override
  @Nonnull
  public Iterator<Result> iterator() { // 获取扫描结果的迭代器，将 Scanner 接口转换为标准的 Java Iterator，支持 foreach 循环和流式操作，返回非空迭代器
    if (scannerIterator == null) { // 检查迭代器是否已初始化，实现延迟加载机制，避免在创建 Scanner 时立即执行数据库查询
      scannerIterator = new ScannerIterator(this); // 首次调用时创建 ScannerIterator 实例，传入当前 Scanner 对象作为数据源，建立迭代器与扫描器的关联
    }
    return scannerIterator; // 返回已初始化的迭代器实例，确保多次调用 iterator() 返回同一个迭代器对象，保持单次遍历语义
  }

  @NotThreadSafe
  public static class ScannerIterator implements Iterator<Result> { // 静态内部类，实现标准的 Java Iterator 接口，将 Scanner 的 one() 方法调用转换为迭代器模式，不支持多线程并发访问

    private final Scanner scanner; // 持有的 Scanner 实例引用，作为迭代器的数据源，通过调用其 one() 方法逐个获取扫描结果
    private Result next; // 缓存下一个待返回的 Result 对象，实现预加载机制，支持 hasNext() 和 next() 方法的高效调用

    public ScannerIterator(Scanner scanner) { // 构造函数，初始化扫描器迭代器，接收 Scanner 实例作为参数
      this.scanner = Objects.requireNonNull(scanner); // 验证 Scanner 参数非空，确保迭代器有有效的数据源，避免空指针异常
    }

    @Override
    public boolean hasNext() { // 检查是否还有下一个结果，实现预加载逻辑，通过缓存 next 对象来支持高效的 hasNext() 调用
      if (next != null) { // 如果已缓存下一个结果，直接返回 true，避免重复调用底层数据库查询
        return true; // 返回 true 表示还有结果可遍历
      }

      try { // 尝试从 Scanner 获取下一个结果，处理可能出现的存储执行异常
        return (next = scanner.one().orElse(null)) != null; // 调用 Scanner 的 one() 方法获取单个结果，使用 Optional 处理可能为空的情况，将结果缓存到 next 字段并判断是否非空
      } catch (ExecutionException e) { // 捕获存储执行异常，将受检异常转换为运行时异常，符合 Iterator 接口的异常处理约定
        throw new RuntimeException(e.getMessage(), e); // 包装为 RuntimeException 重新抛出，保留原始异常信息和堆栈跟踪
      }
    }

    @Override
    public Result next() { // 获取下一个扫描结果，实现标准的 Iterator next() 方法语义，支持逐个遍历扫描结果
      if (!hasNext()) { // 检查是否还有下一个结果，如果没有则抛出 NoSuchElementException 异常，符合 Iterator 接口规范
        throw new NoSuchElementException(); // 抛出无元素异常，提示调用者迭代已结束
      }

      Result ret = next; // 将缓存的下一个结果保存到临时变量，准备返回给调用者
      next = null; // 清空缓存，触发下一次 hasNext() 调用时重新从 Scanner 获取新结果，实现懒加载模式
      return ret; // 返回当前扫描结果给调用者
    }
  }
}
