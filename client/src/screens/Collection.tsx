// Route `collection` (param = collection id, WR-154): one collection's items, read-only. Draft — вид проверяет Aika:
// there is no mockup; built only from DESIGN.md components with its tokens. «‹» back; the collection's name and how
// many items the server sent; three columns of round ItemThumbs with their StatusDot and the name under each; a thumb
// opens the item. What the collection holds and in which order is the server's (GET /collections/{id}); the grid
// rows and the subtitle are `collectionScreen.ts`'s. Renaming and adding/removing items are not here (WR-120).
import { useEffect, useState } from 'react';
import { ActivityIndicator, ScrollView, StyleSheet, Text, View } from 'react-native';
import { getCollection } from '../api/collections.ts';
import { ApiError } from '../api/http.ts';
import type { Collection as CollectionData } from '../collections.ts';
import { collectionSubtitle, gridRows } from '../collectionScreen.ts';
import { API_URL } from '../config.ts';
import { errorText } from '../errors.ts';
import type { ScreenProps } from '../nav.ts';
import { Button } from '../ui/Button.tsx';
import { ItemThumb } from '../ui/ItemThumb.tsx';
import { pressProps } from '../ui/press.ts';
import { ScreenTitle } from '../ui/ScreenTitle.tsx';
import { tokens } from '../ui/tokens.ts';
import { messageOf } from './loadItems.ts';

/** Three thumbs to a row. */
const COLUMNS = 3;
/** Side of a round thumb in points (a drawing size, not a token: DESIGN.md). */
const THUMB = 80;

/** The server's own message for an `ApiError` (404 `UNKNOWN_COLLECTION` included), else the error's text. */
const serverMessage = (e: unknown): string => (e instanceof ApiError ? errorText(e).detail : messageOf(e));

export function Collection({ route, go, back }: ScreenProps) {
  const [collection, setCollection] = useState<CollectionData | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let live = true;
    setCollection(null);
    setError(null);
    getCollection(API_URL, route.param ?? '')
      .then((c) => live && setCollection(c))
      .catch((e: unknown) => live && setError(serverMessage(e)));
    return () => {
      live = false;
    };
  }, [route.param]);

  return (
    <ScrollView style={styles.root} contentContainerStyle={styles.content} testID={collection ? 'screen' : undefined}>
      <View style={styles.header}>
        <Button label="‹" kind="quiet" onPress={back} />
        <View style={styles.title}>
          {collection && <ScreenTitle title={collection.name} subtitle={collectionSubtitle(collection.items)} />}
        </View>
      </View>
      {error !== null && <Text style={styles.error}>{error}</Text>}
      {error === null && collection === null && <ActivityIndicator color={tokens.colour['ink-soft']} />}
      {collection && collection.items.length === 0 && <Text style={styles.empty}>Здесь пока пусто</Text>}
      {collection &&
        gridRows(collection.items, COLUMNS).map((row, r) => (
          <View key={`row-${r}`} style={styles.row}>
            {row.map((item, c) =>
              item === null ? (
                <View key={`empty-${c}`} style={styles.cell} />
              ) : (
                <View key={item.id} style={styles.cell} {...pressProps(() => go({ name: 'item', param: item.id }), item.name)}>
                  <ItemThumb item={item} shape="round" size={THUMB} withStatus />
                  <Text style={styles.name} numberOfLines={1} ellipsizeMode="tail">
                    {item.name}
                  </Text>
                </View>
              ),
            )}
          </View>
        ))}
    </ScrollView>
  );
}

const styles = StyleSheet.create({
  root: { flex: 1 },
  content: { paddingBottom: tokens.space.lg },
  header: { flexDirection: 'row', alignItems: 'center', gap: tokens.space.sm },
  title: { flex: 1 },
  error: { marginTop: tokens.space.sm, fontSize: tokens.font.size.sm, color: tokens.colour.terracotta },
  empty: { marginTop: tokens.space.md, fontSize: tokens.font.size.sm, color: tokens.colour['ink-faint'] },
  row: { flexDirection: 'row', gap: tokens.space.sm, marginBottom: tokens.space.md },
  cell: { flex: 1, alignItems: 'center', gap: tokens.space.xs, minWidth: 0 },
  name: { alignSelf: 'stretch', textAlign: 'center', fontSize: tokens.font.size.xs, fontWeight: '700', color: tokens.colour.ink },
});
