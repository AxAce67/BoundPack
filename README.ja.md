<div align="center">

<img src=".github/icon.png" width="96" height="96" alt="">

# BoundPack

プレイヤーのデータと一緒に保存される、Minecraft サーバー（Paper / Purpur）用のバックパック

[![build](https://img.shields.io/github/actions/workflow/status/AxAce67/BoundPack/ci.yml?branch=main&label=build)](https://github.com/AxAce67/BoundPack/actions/workflows/ci.yml) [![license](https://img.shields.io/github/license/AxAce67/BoundPack)](LICENSE)<br>
![Minecraft](https://img.shields.io/badge/Minecraft-1.20.6%E2%80%9326.3-62B47A) ![server](https://img.shields.io/badge/server-Paper%20%7C%20Purpur-1E88E5) ![Java](https://img.shields.io/badge/Java-21%2B-E76F00)

[English](README.md) | **日本語**

</div>

プレイヤーごとに、チェストのようなバックパックを持てるプラグインです。`/bp` かバックパックのアイテム（バンドル）で開き、
チェストと同じようにアイテムを出し入れできます。

- 大きさは 1〜6 行、最大 10 ページ。権限で決めるか、`/bp upgrade` で大きくできます
- `/bp sort` で、全ページの中身をまとめて並べ替えます
- 中身は**プレイヤーのデータの中に、インベントリと一緒に**保存されます。サーバーが落ちても両方が一緒に
  戻るため、アイテムが増殖しません。データベースの準備も不要です
- プレイヤーのデータをサーバー間で同期するプラグインを使うと、バックパックも一緒に運ばれます
- バックパックのアイテムは、落とせない・しまえない・死んでもなくなりません。中身はプレイヤーに
  結びついているので、アイテムを複製しても意味がありません
- アイテムは 1.21.2 以降ではバンドル（それより前はチェスト）で、クラフトでも作れます（周りを革、上に糸、
  真ん中にチェスト）。バックパックのバンドル自体には、アイテムは入りません
- 自動回収（任意）: インベントリに入りきらないアイテムを拾ったとき、バックパックに入れます（`/bp pickup`）
- 指定したアイテム（とシュルカーボックス）を入れられないようにできます
- 死んだときは、中身を残すか、他のアイテムと一緒に落とすかを選べます。他のプラグイン（墓プラグインなど）は
  `BackpackDeathDropEvent` で中身を受け取れます
- 指定したワールドや、他のプレイヤーと戦った直後は開けないようにできます
- リソースパックで見た目を変えられます（custom model data、1.21.4 以降は item model）
- メッセージは日本語と英語。プレイヤーのゲームの言語に合わせて自動で切り替え

## 動作環境

- Paper 1.20.6〜26.x（Purpur などのフォークも可）。Spigot と Folia には対応していません。
- Java 21 以降

## 複数のサーバーで使う（HuskSync）

バックパックの中身はプレイヤーのデータの一部なので、[HuskSync](https://william278.net/project/husksync) を使えば、
追加の設定なしでサーバー間を一緒に移動します。HuskSync の `synchronization.features` で `persistent_data` が
有効になっている必要があります（標準で有効です）。BoundPack は HuskSync より先に読み込まれ、プレイヤーが抜けるとき、
HuskSync がデータを記録する前に保存を済ませます。

HuskSync 4.1.0 とサーバー2台で、次のことを確認しています。
- 中身がプレイヤーと一緒に移動する
- 変更した直後に抜けても、消えたり増えたりしない
- サーバーを強制終了しても、インベントリとバックパックが一緒に戻る（増殖しない）

`scripts/husksync-test.sh` で同じテストを実行できます（Docker と、お使いの HuskSync の jar が必要です）。

## コマンド

| コマンド | 権限 | |
|---|---|---|
| `/bp` | `boundpack.use` | バックパックを開く |
| `/bp pickup [on\|off]` | `boundpack.use` | バックパックへの自動回収（標準はオフ） |
| `/bp sort` | `boundpack.use` | バックパックを並べ替える |
| `/bp upgrade [confirm]` | `boundpack.use` | 次の大きさと費用を見る／大きくする（アップグレードが有効なとき） |
| `/bp give [プレイヤー]` | `boundpack.admin` | バックパックのアイテムを渡す |
| `/bp open <プレイヤー>` | `boundpack.admin` | オンラインのプレイヤーのバックパックを開く |
| `/bp reload` | `boundpack.admin` | 設定とメッセージを再読み込み |

`boundpack.use` は全員、`boundpack.admin` は OP に付きます。`boundpack.rows.1`〜`boundpack.rows.6`、
`boundpack.pages.2`〜`boundpack.pages.10` があると、その行数・ページ数になります（大きいほうが優先。標準では誰にも付きません）。
行数やページ数が減っても、そこにあったアイテムは消えずに残り、戻すと再び使えます。

## 設定

設定項目は [config.yml](src/main/resources/config.yml) を参照してください。

| 項目 | 内容 |
|---|---|
| `backpack.rows` | 行数（1〜6） |
| `backpack.pages` | ページ数（1〜10）。2 以上のときは、1ページ最大 5 行と、ページ切り替えの行になります |
| `backpack.disabled-worlds` | バックパックを開けないワールド |
| `backpack.combat-seconds` | 他のプレイヤーと戦ったあと、開けない秒数（0 で無効） |
| `item.custom-model-data` / `item.model` | リソースパック用の見た目（`model` は 1.21.4 以降） |
| `upgrades` | `/bp upgrade` で大きくする段階と、その費用（レベルとアイテム） |
| `backpack.open-command` | `false` にすると、アイテムからしか開けない |
| `backpack.blocked-items` | 入れられないアイテム（例: `[ENDER_CHEST]`） |
| `backpack.allow-shulker-boxes` | シュルカーボックスを入れてよいか |
| `backpack.on-death` | `keep`（残す）か `drop`（落とす）。keepInventory のときは落としません |
| `item.locked` | アイテムを落とせない・しまえない・死んでもなくならないようにする |
| `item.give-on-join` | 参加したとき、アイテムを持っていなければ渡す |
| `item.material` | アイテムの種類（標準はバンドル。1.21.2 より前のサーバーではチェストになる） |
| `recipe` | クラフトのレシピ（形と材料を変えられる。`enabled: false` で無効） |
| `auto-pickup.allowed` | 自動回収を使えるようにするか |
| `auto-pickup.default` | まだ選んでいないプレイヤーの自動回収（標準はオフ） |

メッセージを変えたいときは、`plugins/BoundPack/lang/messages_ja.properties` を作り、変えたいキーだけを書いて
ください。キーの一覧は [messages_ja.properties](src/main/resources/lang/messages_ja.properties) にあります。

## 増殖を防ぐしくみ

- 1つのバックパックにつき、画面は1つだけです。持ち主と管理者が同時に開いても同じ画面を共有するので、
  同じアイテムを2回取り出すことはできません。
- 変更は、次の tick の最初（サーバーの自動保存より前）と、閉じたとき・抜けたとき・死んだとき・停止したときに、
  プレイヤーのデータに書き込みます。
- 保存された中身を読めないとき（古いバージョンに戻したときなど）は、バックパックを開かず、何も上書きしません。

CI では、実際のサーバーとボットを使って、保存、入れられないアイテム、サーバーを強制終了したときに増殖しないこと、
2人で同時に開いたとき、死んだときの動作を毎回テストしています。

## ビルド

```bash
./gradlew build                         # build/libs に jar を作成し、単体テストを実行
./gradlew runServer                     # テスト用サーバー
scripts/e2e-test.sh 1.20.6 1.21.11      # 実サーバーとボットでテスト（Node.js が必要）
HUSKSYNC_JAR=... scripts/husksync-test.sh 1.21.11   # HuskSync とサーバー2台でテスト（Docker が必要）
```

## ライセンス

[MIT](LICENSE)
