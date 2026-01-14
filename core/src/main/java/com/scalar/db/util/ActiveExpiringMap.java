package com.scalar.db.util; // 包声明，定义该类属于 scalardb 的 util 工具包

import com.google.common.annotations.VisibleForTesting; // 导入 Google Guava 的测试可见性注解，用于标记仅测试可见的方法
import com.google.common.util.concurrent.Uninterruptibles; // 导入 Google Guava 的不可中断工具类，用于线程休眠
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings; // 导入 FindBugs 的警告抑制注解，用于忽略特定的静态分析警告
import java.util.AbstractCollection; // 导入 Java 集合框架的抽象集合类
import java.util.AbstractMap; // 导入 Java 集合框架的抽象映射类
import java.util.AbstractSet; // 导入 Java 集合框架的抽象集合类
import java.util.Collection; // 导入 Java 集合接口
import java.util.Iterator; // 导入 Java 迭代器接口
import java.util.Map; // 导入 Java 映射接口
import java.util.Map.Entry; // 导入 Java 映射条目接口
import java.util.Optional; // 导入 Java 可选值容器类，用于包装可能为空的值
import java.util.Set; // 导入 Java 集合接口
import java.util.concurrent.ConcurrentHashMap; // 导入 Java 并发哈希映射，提供线程安全的映射实现
import java.util.concurrent.ConcurrentMap; // 导入 Java 并发映射接口
import java.util.concurrent.TimeUnit; // 导入 Java 时间单位枚举，用于指定时间单位
import java.util.concurrent.atomic.AtomicLong; // 导入 Java 原子长整型类，提供线程安全的数值操作
import java.util.function.BiConsumer; // 导入 Java 双参数消费者函数式接口
import java.util.function.BiFunction; // 导入 Java 双参数函数式接口
import java.util.function.Function; // 导入 Java 单参数函数式接口
import javax.annotation.Nullable; // 导入可空注解，用于标记可能为空的返回值或参数
import javax.annotation.concurrent.ThreadSafe; // 导入线程安全注解，标记该类是线程安全的

@ThreadSafe // 标记该类为线程安全的，可以在多线程环境下安全使用
public class ActiveExpiringMap<K, V> { // 定义一个支持活跃过期机制的线程安全映射类，K 是键类型，V 是值类型
  private final ConcurrentMap<K, ValueHolder> map; // 使用并发哈希映射存储键值对，ValueHolder 包装实际值并管理过期时间
  private final long valueLifetimeMillis; // 值的生命周期（毫秒），超过此时间未访问的值将被视为过期
  private final long valueExpirationThreadIntervalMillis; // 值过期检查线程的执行间隔（毫秒），控制过期检查的频率
  private final BiConsumer<K, V> valueExpirationHandler; // 值过期时的回调处理器，当值被移除时会调用此处理器

  public ActiveExpiringMap( // 构造函数，初始化活跃过期映射
      long valueLifetimeMillis, // 参数：值的生命周期（毫秒）
      long valueExpirationThreadIntervalMillis, // 参数：过期检查线程的执行间隔（毫秒）
      BiConsumer<K, V> valueExpirationHandler) { // 参数：值过期时的回调处理器
    map = new ConcurrentHashMap<>(); // 初始化并发哈希映射实例
    this.valueLifetimeMillis = valueLifetimeMillis; // 设置值生命周期
    this.valueExpirationThreadIntervalMillis = valueExpirationThreadIntervalMillis; // 设置过期检查线程间隔
    this.valueExpirationHandler = valueExpirationHandler; // 设置过期回调处理器
    if (valueLifetimeMillis > 0) { // 如果值生命周期大于0，表示需要启用过期机制
      startValueExpirationThread(); // 启动后台过期检查线程，定期清理过期值
    }
  }

  private void startValueExpirationThread() { // 启动值过期检查线程的方法
    Thread expirationThread = // 创建一个新的线程用于执行过期检查任务
        new Thread( // 线程构造函数，传入 Runnable 接口的实现
            () -> { // 使用 Lambda 表达式定义线程的执行逻辑
              while (true) { // 无限循环，持续执行过期检查
                map.entrySet().stream() // 获取映射的所有条目并转换为流
                    .filter(e -> e.getValue().isExpired()) // 过滤出已过期的条目
                    .map(Entry::getKey) // 提取过期条目的键
                    .forEach( // 对每个过期的键执行移除操作
                        key -> { // Lambda 表达式处理每个过期键
                          ValueHolder value = map.remove(key); // 从映射中移除该键对应的值
                          if (value != null) { // 如果值存在（未被其他线程并发移除）
                            valueExpirationHandler.accept(key, value.get()); // 调用过期回调处理器，通知键值对已过期
                          }
                        });
                Uninterruptibles.sleepUninterruptibly( // 不可中断地休眠指定时间
                    valueExpirationThreadIntervalMillis, TimeUnit.MILLISECONDS); // 使用配置的间隔时间（毫秒）
              }
            });
    expirationThread.setDaemon(true); // 将线程设置为守护线程，当主线程结束时该线程也会退出
    expirationThread.setName("value expiration thread"); // 设置线程名称为 "value expiration thread"，便于调试和监控
    expirationThread.start(); // 启动线程，开始执行过期检查任务
  }

  public Optional<V> get(K key) { // 根据键获取值的方法，返回 Optional 包装的值
    ValueHolder value = map.get(key); // 从映射中获取键对应的 ValueHolder
    if (value == null) { // 如果值不存在
      return Optional.empty(); // 返回空的 Optional，表示键不存在
    }
    value.updateExpirationTime(); // 更新值的最后访问时间，延长其生命周期
    return Optional.of(value.get()); // 返回包装实际值的 Optional
  }

  public Optional<V> putIfAbsent(K key, V value) { // 如果键不存在则插入值的方法，返回 Optional 包装的旧值
    ValueHolder prev = map.putIfAbsent(key, new ValueHolder(value)); // 原子性地插入键值对，仅当键不存在时才插入
    return prev == null ? Optional.empty() : Optional.of(prev.get()); // 如果之前没有值返回空 Optional，否则返回旧值的 Optional
  }

  public Optional<V> put(K key, V value) { // 插入或更新键值对的方法，返回 Optional 包装的旧值
    ValueHolder prev = map.put(key, new ValueHolder(value)); // 将键值对放入映射，覆盖已存在的值
    return prev == null ? Optional.empty() : Optional.of(prev.get()); // 如果之前没有值返回空 Optional，否则返回旧值的 Optional
  }

  public Optional<V> computeIfAbsent(K key, Function<? super K, ? extends V> mappingFunction) { // 如果键不存在则计算并插入值的方法
    ValueHolder prev = map.computeIfAbsent(key, mappingFunction.andThen(ValueHolder::new)); // 原子性地计算值并插入，使用函数式接口转换
    return prev == null ? Optional.empty() : Optional.of(prev.get()); // 如果之前没有值返回空 Optional，否则返回旧值的 Optional
  }

  public Optional<V> computeIfPresent( // 如果键存在则重新计算值的方法
      K key, BiFunction<? super K, ? super V, ? extends V> remappingFunction) { // 参数：键和重新计算函数
    ValueHolder prev = // 原子性地重新计算已存在键的值
        map.computeIfPresent( // 调用并发映射的 computeIfPresent 方法
            key, // 要处理的键
            (k, oldValue) -> { // Lambda 表达式处理键和旧值
              V newValue = remappingFunction.apply(k, oldValue.get()); // 应用重新计算函数获取新值
              return new ValueHolder(newValue); // 将新值包装在 ValueHolder 中
            });
    return prev == null ? Optional.empty() : Optional.of(prev.get()); // 如果之前没有值返回空 Optional，否则返回旧值的 Optional
  }

  public boolean containsKey(K key) { // 检查映射中是否包含指定键的方法
    return map.containsKey(key); // 委托给底层并发映射的 containsKey 方法
  }

  public boolean containsValue(V value) { // 检查映射中是否包含指定值的方法
    return map.values().stream().map(ValueHolder::get).anyMatch(value::equals); // 将所有 ValueHolder 转换为实际值并检查是否匹配
  }

  public Optional<V> remove(K key) { // 移除指定键的方法，返回 Optional 包装的值
    ValueHolder prev = map.remove(key); // 从映射中移除键对应的 ValueHolder
    return prev == null ? Optional.empty() : Optional.of(prev.get()); // 如果值不存在返回空 Optional，否则返回值的 Optional
  }

  public Set<K> keySet() { // 获取所有键的集合的方法
    return map.keySet(); // 委托给底层并发映射的 keySet 方法
  }

  public Collection<V> values() { // 获取所有值的集合的方法
    Collection<ValueHolder> values = map.values(); // 获取所有 ValueHolder 的集合
    return new AbstractCollection<V>() { // 返回一个抽象集合的匿名子类，将 ValueHolder 转换为实际值
      @Override
      public Iterator<V> iterator() { // 实现迭代器方法，提供值的遍历功能
        return new Iterator<V>() { // 创建一个匿名迭代器
          private final Iterator<ValueHolder> valueIterator = values.iterator(); // 使用 ValueHolder 集合的迭代器

          @Override
          public boolean hasNext() { // 检查是否还有下一个元素
            return valueIterator.hasNext(); // 委托给底层迭代器的 hasNext 方法
          }

          @Override
          public V next() { // 获取下一个元素
            ValueHolder next = valueIterator.next(); // 从底层迭代器获取下一个 ValueHolder
            return next.get(); // 返回 ValueHolder 包装的实际值
          }

          @Override
          public void remove() { // 移除当前元素
            valueIterator.remove(); // 委托给底层迭代器的 remove 方法
          }
        };
      }

      @Override
      public int size() { // 返回集合的大小
        return values.size(); // 委托给 ValueHolder 集合的 size 方法
      }
    };
  }

  public Set<Map.Entry<K, V>> entrySet() { // 获取所有键值对条目的集合的方法
    return new AbstractSet<Entry<K, V>>() { // 返回一个抽象集合的匿名子类，提供键值对条目的视图
      private final Set<Entry<K, ValueHolder>> entries = map.entrySet(); // 获取底层映射的条目集合

      @Override
      public Iterator<Entry<K, V>> iterator() { // 实现迭代器方法，提供条目的遍历功能
        return new Iterator<Entry<K, V>>() { // 创建一个匿名迭代器
          private final Iterator<Entry<K, ValueHolder>> entryIterator = entries.iterator(); // 使用底层条目集合的迭代器

          @Override
          public boolean hasNext() { // 检查是否还有下一个元素
            return entryIterator.hasNext(); // 委托给底层迭代器的 hasNext 方法
          }

          @SuppressFBWarnings("SE_BAD_FIELD") // 抑制 FindBugs 的序列化警告，因为此实现不涉及序列化
          @Override
          public Entry<K, V> next() { // 获取下一个元素
            Entry<K, ValueHolder> next = entryIterator.next(); // 从底层迭代器获取下一个条目
            return new AbstractMap.SimpleEntry<K, V>(next.getKey(), next.getValue().get()) { // 创建一个简单的条目对象
              @Override
              public V setValue(V value) { // 重写 setValue 方法
                throw new UnsupportedOperationException(); // 抛出不支持操作异常，防止通过条目修改值
              }
            };
          }

          @Override
          public void remove() { // 移除当前元素
            entryIterator.remove(); // 委托给底层迭代器的 remove 方法
          }
        };
      }

      @Override
      public int size() { // 返回集合的大小
        return entries.size(); // 委托给底层条目集合的 size 方法
      }
    };
  }

  public void updateExpirationTime(K key) { // 更新指定键的过期时间的方法
    ValueHolder value = map.get(key); // 从映射中获取键对应的 ValueHolder
    if (value != null) { // 如果值存在
      value.updateExpirationTime(); // 更新值的最后访问时间，延长其生命周期
    }
  }

  @VisibleForTesting // 标记为仅测试可见，用于单元测试中访问内部状态
  @Nullable // 标记返回值可能为空
  ValueHolder getValueHolder(K key) { // 获取指定键的 ValueHolder 的方法，仅供测试使用
    return map.get(key); // 直接返回映射中的 ValueHolder，不进行过期时间更新
  }

  @VisibleForTesting // 标记为仅测试可见，用于单元测试中验证内部行为
  class ValueHolder { // 内部类，用于包装实际值并管理其过期时间
    private final V value; // 存储的实际值，使用 final 保证不可变性
    private final AtomicLong lastUpdateTime = new AtomicLong(); // 原子长整型，记录值的最后更新时间，保证线程安全

    public ValueHolder(V value) { // ValueHolder 的构造函数
      this.value = value; // 保存实际值
      updateExpirationTime(); // 初始化时设置过期时间
    }

    public void updateExpirationTime() { // 更新过期时间的方法
      lastUpdateTime.set(System.currentTimeMillis()); // 将最后更新时间设置为当前时间戳
    }

    public boolean isExpired() { // 检查值是否已过期的方法
      return System.currentTimeMillis() - lastUpdateTime.get() >= valueLifetimeMillis; // 计算当前时间与最后更新时间的差值，判断是否超过生命周期
    }

    public V get() { // 获取实际值的方法
      return value; // 返回存储的实际值
    }

    public long getLastUpdateTime() { // 获取最后更新时间的方法
      return lastUpdateTime.get(); // 返回原子变量的值
    }
  }
}