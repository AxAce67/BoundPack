<div align="center">

<img src=".github/icon.png" width="96" height="96" alt="">

# BoundPack

アイテムを入れて持ち歩けるバックパックを追加する（Minecraft プラグイン、Paper / Purpur）

[![build](https://img.shields.io/github/actions/workflow/status/AxAce67/BoundPack/ci.yml?branch=main&label=build)](https://github.com/AxAce67/BoundPack/actions/workflows/ci.yml) [![release](https://img.shields.io/github/v/release/AxAce67/BoundPack?include_prereleases&label=release)](https://github.com/AxAce67/BoundPack/releases) [![license](https://img.shields.io/github/license/AxAce67/BoundPack)](LICENSE)<br>
![Minecraft](https://img.shields.io/badge/Minecraft-1.20.6%E2%80%9326.3-62B47A) ![server](https://img.shields.io/badge/server-Paper%20%7C%20Purpur-1E88E5) ![Java](https://img.shields.io/badge/Java-21%2B-E76F00)

[English](README.md) | **日本語**

</div>

ダウンロード: [CraftShelf](https://shelf.aki.sh/p/boundpack) · [GitHub Releases](https://github.com/AxAce67/BoundPack/releases)

採掘中に持ち物がいっぱいになったら、`/bp` で自分のバックパックを開けます。チェストと同じように、その場で荷物を出し入れできます。

<img src=".github/images/ja/menu.jpg" width="100%" alt="バックパックの画面">

## できること

- 大きさは、初期設定では 3 行です。最大で 6 行、または 5 行 × 10 ページまで広げられ、権限でプレイヤーごとに変えることもできます
- 経験値レベルとアイテムを払って、プレイヤーが自分で広げられるようにもできます（初期設定はオフ）
- 中身はインベントリと同じ場所に保存します。サーバーが落ちたときは両方が同じ時点に戻るので、アイテムは増えません。データベースも不要です
- インベントリがいっぱいのときに、拾ったアイテムをバックパックへ入れられます。プレイヤーが `/bp pickup` で切り替えます
- `/bp find ダイヤ` のように打つと、アイテムがどのページにあるか探せます。`/bp sort` で、すべてのページをまとめて並べ替えます。`/bp sort auto` で、開くたびに並べ替えます
- 死んだときに中身を残すか落とすかを選べます。落とす設定で [BoundGrave](https://github.com/AxAce67/BoundGrave) も入れると、中身はお墓に入ります
- 入れられないアイテムや、開けないワールドを決められます
- [HuskSync](https://william278.net/project/husksync) を使っていれば、別のサーバーへ移っても中身はそのままです

## はじめ方

1. jar を `plugins/` に入れてサーバーを起動します。これで全員が `/bp` を使えます。
2. アイテムからも開きたいときは、作業台で作ります。真ん中にチェスト、その上に糸、残りの 7 マスに革を置きます。管理者は `/bp give <プレイヤー>` でも渡せます。
3. 大きさなどは `plugins/BoundPack/config.yml` で変え、`/bp reload` で反映します。

中身はアイテムではなくプレイヤーのものです。バックパックのアイテムをなくしても中身は消えず、複製しても中身は増えません。

### 別のページに鉱石を移す

複数ページが使える場合は、ダイヤをいったん自分の持ち物に戻し、下の矢印で次のページに移ってから入れ直します。ページ番号が分かっていれば、`/bp 2` のように直接開けます。

入れた場所を忘れたら、同じ種類のアイテムを手に持って `/bp find` と打ち、表示されたページ番号を押してください。

![ダイヤを次のページに移す](docs/images/transfer-ja.gif)

### 手持ちが満杯でもダイヤを拾う

`/bp pickup on` にして、手持ちがいっぱいのままダイヤを 5 個拾います。拾う前と後で `/bp find diamond` を使うと、バックパックの中のダイヤが 23 個から 28 個に増えたのが分かります。

`/bp` を開くと、もともとあったダイヤの束にまとまっています。自動収納を止めるには `/bp pickup off` を使います。

<details>
<summary>実演を見る　手持ちが満杯でもダイヤを拾う</summary>

![丸石で手持ちを埋めたまま、ダイヤが23個から28個に増える](docs/images/auto-ja.gif)

</details>

### バックパックを 4 行から 5 行に広げる

管理者が拡張を有効にしていると、`/bp upgrade` で次の大きさと費用が分かります。この例では 20 レベルと金インゴット 16 個を使い、`/bp upgrade confirm` で 1 行増やしました。

初期設定では 3 行で、有料の拡張は無効です。撮影では `upgrades.enabled` を有効にし、拡張前と後で `/bp` を開き直しました。

<details>
<summary>実演を見る　バックパックを 4 行から 5 行に広げる</summary>

![必要なレベルと金の数を見て、5行目を追加](docs/images/upgrade-ja.gif)

</details>

## コマンドと権限

| コマンド | 権限 | 内容 |
|---|---|---|
| `/bp` | `boundpack.use` | バックパックを開く |
| `/bp <番号>` | `boundpack.use` | そのページを開く |
| `/bp find <アイテム>` | `boundpack.use` | アイテムがどのページにあるか探す。名前を省くと、手に持っているものと同じ種類を探す |
| `/bp recover` | `boundpack.use` | サイズ変更で隠れたスタックを空き枠へ移す。先にバックパックを閉じる。入りきらない分は元の枠に残る |
| `/bp sort` | `boundpack.use` | 並べ替える |
| `/bp sort auto [on\|off]` | `boundpack.use` | 開くたびに並べ替えるか（初期設定はオフ） |
| `/bp pickup [on\|off]` | `boundpack.use` | 拾ったアイテムをバックパックへ入れるか（初期設定はオフ） |
| `/bp upgrade [confirm]` | `boundpack.use` | 次の大きさと必要なものを見る。`confirm` で広げる |
| `/bp give [プレイヤー]` | `boundpack.admin` | バックパックのアイテムを渡す |
| `/bp open <プレイヤー>` | `boundpack.admin` | オンラインの人のバックパックを開く |
| `/bp reload` | `boundpack.admin` | 設定とメッセージを再読み込みする |

`boundpack.use` は全員に、`boundpack.admin` は OP にあります。

大きさを変える権限は `boundpack.rows.1`〜`boundpack.rows.6` と `boundpack.pages.2`〜`boundpack.pages.10` です。いくつもあるときは
一番大きいものを使います。初期設定では誰にもありません。あとで小さくしても、はみ出したアイテムは残り、大きさを戻すとまた使えます。

## 設定

`plugins/BoundPack/config.yml` にあります。ファイルの中に英語の説明も付いています。

| 項目 | 初期設定 | 内容 |
|---|---|---|
| `language` | `auto` | メッセージの言語。`auto` はプレイヤーのゲームの言語 |
| `update-check` | `true` | 新しい版が出たことを、管理者とコンソールに知らせる |
| `backpack.rows` | `3` | 行数（1〜6） |
| `backpack.pages` | `1` | ページ数（1〜10）。2 以上にすると、1 ページは 5 行までになる |
| `backpack.open-command` | `true` | `false` にすると、アイテムからしか開けない |
| `backpack.blocked-items` | なし | 入れられないアイテム。例: `[ENDER_CHEST]` |
| `backpack.allow-shulker-boxes` | `true` | シュルカーボックスを入れてよいか |
| `backpack.on-death` | `keep` | 死んだとき、中身を残す（`keep`）か落とす（`drop`）か。keepInventory のときは落とさない |
| `backpack.disabled-worlds` | なし | 開けないワールド |
| `backpack.combat-seconds` | `0` | 他のプレイヤーと戦ったあと、開けない秒数 |
| `backpack.title`、`backpack.sounds` | | 画面の題名（空ならそれぞれの人の言語で表示）と、音を鳴らすか |
| `item.enabled` | `true` | バックパックのアイテムを使うか |
| `item.material` | `BUNDLE` | アイテムの種類。1.21.2 より前のサーバーではチェストになる |
| `item.name`、`item.lore` | | アイテムの名前と説明。決めなければ、それぞれの人の言語で表示 |
| `item.give-on-join` | `false` | 参加したとき、持っていなければ渡す |
| `item.locked` | `true` | 捨てたり、しまったり、死んで落としたりできないようにする |
| `item.custom-model-data`、`item.model` | なし | リソースパックで見た目を変えるとき。`model` は 1.21.4 以降 |
| `recipe` | 革、糸、チェスト | 作り方。`enabled: false` で作れなくする |
| `auto-pickup.allowed` | `true` | `/bp pickup` を使えるようにするか |
| `auto-pickup.default` | `false` | まだ選んでいない人の初期状態 |
| `auto-sort.allowed` | `true` | `/bp sort auto` を使えるようにするか |
| `auto-sort.default` | `false` | まだ選んでいない人の初期状態 |
| `search.japanese-names` | `true` | 日本語の名前でも検索できるようにする。日本語で初めて検索したときに、Mojang から名前をダウンロードする |
| `upgrades` | オフ | `/bp upgrade` の段階と、必要なレベルとアイテム |

メッセージを変えるには、`plugins/BoundPack/lang/messages_ja.properties` を作り、変えたいものだけを書きます。
一覧は [messages_ja.properties](src/main/resources/lang/messages_ja.properties) にあります。

## 複数のサーバーで使う

バックパックの中身はプレイヤーのデータに入っているので、HuskSync がそのまま運びます。HuskSync の `synchronization.features` で
`persistent_data` が有効になっている必要があります（初期設定で有効です）。

HuskSync 4.1.0 とサーバー 2 台で、次のことを確かめました。

- 中身がプレイヤーと一緒に移る
- 中身を変えた直後に抜けても、消えたり増えたりしない
- サーバーを強制終了しても、インベントリとバックパックが同じ時点に戻る

## アイテムが増えない仕組み

- 持ち主と管理者が同時に開いても、同じ画面を見ています。同じアイテムを 2 回取り出すことはできません。
- 中身を変えると、次の tick の始めにプレイヤーのデータへ書きます。サーバーの自動保存より先です。
- 保存した中身を読めないときは、バックパックを開かず、上書きもしません。古い版に戻したときなどに起こります。

コードを変えるたびに、本物のサーバーとボットでこれらを試しています。

## 他のプラグインから使う

死んだときに落ちる中身は、`BackpackDeathDropEvent` で受け取れます。お墓のプラグインなどに使えます。

## 動作環境

- Paper 1.20.6〜26.3、または Purpur などの派生版。Spigot と Folia では動きません
- Java 21 以降
- メッセージは日本語と英語。プレイヤーのゲームの言語に合わせます
- 日本語で初めて検索したときに、日本語のアイテム名を Mojang からダウンロードします（約 1 MB、Minecraft のバージョンごとに 1 回）。止めるには `search.japanese-names: false` にします
- サーバーのバージョンや人数などの統計を、匿名で [bStats](https://bstats.org) に送ります。止めるには `plugins/bStats/config.yml` で `enabled: false` にします
- 新しい版があるかを、1 日 2 回 [CraftShelf](https://shelf.aki.sh) に問い合わせます。送るのは、このプラグインと Minecraft のバージョンだけです。止めるには `config.yml` で `update-check: false` にします

## ビルド

```bash
./gradlew build                         # build/libs に jar を作り、単体テストも動かす
./gradlew runServer                     # テスト用のサーバー
scripts/e2e-test.sh 1.20.6 1.21.11      # 本物のサーバーとボットで試す（Node.js が必要）
HUSKSYNC_JAR=... scripts/husksync-test.sh 1.21.11   # HuskSync とサーバー 2 台で試す（Docker が必要）
```

## ライセンス

[MIT](LICENSE)
