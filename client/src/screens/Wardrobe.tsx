// Route `wardrobe`: «Мой шкаф» — how many items, where they are now, and the collections. Draft — вид проверяет Aika.
// Layout of the mockup «2 · Шкаф»; built only from DESIGN.md components with its tokens. Counting is the client's
// `countsByStatus` (filter.ts); what a collection holds is the server's (GET /collections). Logic: src/wardrobe.ts.
import { useEffect, useState } from 'react';
import { ActivityIndicator, type LayoutChangeEvent, ScrollView, StyleSheet, Text, View } from 'react-native';
import { listCollections } from '../api/collections.ts';
import { ApiError } from '../api/http.ts';
import { listItems } from '../api/items.ts';
import { type CollectionSummary, collectionCard } from '../collections.ts';
import { API_URL } from '../config.ts';
import { errorText } from '../errors.ts';
import { countsByStatus } from '../filter.ts';
import type { Item } from '../items.ts';
import type { ScreenProps } from '../nav.ts';
import { Chip } from '../ui/Chip.tsx';
import { CollectionCard } from '../ui/CollectionCard.tsx';
import { NewCard } from '../ui/NewCard.tsx';
import { RoundAction } from '../ui/RoundAction.tsx';
import { ScreenTitle } from '../ui/ScreenTitle.tsx';
import { SectionTitle } from '../ui/SectionTitle.tsx';
import { StatusDot } from '../ui/StatusDot.tsx';
import { tokens } from '../ui/tokens.ts';
import { statusChips, subtitle } from '../wardrobe.ts';
import { messageOf } from './loadItems.ts';

/** The server's own message for an `ApiError`, else the error's text. */
const serverMessage = (e: unknown): string => (e instanceof ApiError ? errorText(e).detail : messageOf(e));

export function Wardrobe({ go }: ScreenProps) {
  const [items, setItems] = useState<Item[] | null>(null);
  const [itemsError, setItemsError] = useState<string | null>(null);
  const [collections, setCollections] = useState<CollectionSummary[] | null>(null);
  const [collectionsError, setCollectionsError] = useState<string | null>(null);
  // A grid cell is half the grid less the gap, in points measured from the grid (a percentage width let the
  // collage of CollectionCard wrap into one column on the web).
  const [cellWidth, setCellWidth] = useState(0);
  const onGridLayout = (e: LayoutChangeEvent) => {
    const next = Math.floor((e.nativeEvent.layout.width - tokens.space.md) / 2);
    if (next !== cellWidth) setCellWidth(next);
  };
  const cell = { width: cellWidth };

  useEffect(() => {
    let live = true;
    listItems(API_URL)
      .then((i) => live && setItems(i))
      .catch((e: unknown) => live && setItemsError(serverMessage(e)));
    listCollections(API_URL)
      .then((c) => live && setCollections(c))
      .catch((e: unknown) => live && setCollectionsError(serverMessage(e)));
    return () => {
      live = false;
    };
  }, []);

  return (
    <ScrollView style={styles.root} testID={items ? 'screen' : undefined}>
      <ScreenTitle title="Мой шкаф" subtitle={items ? subtitle(items.length) : undefined} />
      <View style={styles.actions}>
        <RoundAction icon="wear" accent="plum" label="Носка" onPress={() => go({ name: 'wear' })} />
        {/* No wish list exists yet: «Хочу» has no screen to open. */}
        <RoundAction icon="want" accent="terracotta" label="Хочу" />
        <RoundAction icon="trip" accent="mustard" label="Поездка" onPress={() => go({ name: 'trip' })} />
        <RoundAction icon="shouldBuy" accent="sage" label="Нужно ли?" onPress={() => go({ name: 'buy' })} />
      </View>

      <SectionTitle title="Где вещи сейчас" />
      {itemsError !== null && <Text style={styles.error}>Не удалось загрузить вещи: {itemsError}</Text>}
      {itemsError === null && items === null && <ActivityIndicator color={tokens.colour['ink-soft']} />}
      {items && (
        <View style={styles.chips}>
          {statusChips(countsByStatus(items), items.length).map((c) =>
            c.key === 'ALL' ? (
              <Chip key={c.key} label={c.label} count={c.count} selected onPress={() => go({ name: 'list' })} />
            ) : (
              <View key={c.key} style={styles.statusChip}>
                <StatusDot status={c.key} withWord={false} />
                <Chip label={c.label} count={c.count} onPress={() => go({ name: 'list', param: c.key })} />
              </View>
            ),
          )}
        </View>
      )}

      <SectionTitle title="Подборки" />
      {collectionsError !== null && <Text style={styles.error}>{collectionsError}</Text>}
      {collectionsError === null && collections === null && <ActivityIndicator color={tokens.colour['ink-soft']} />}
      {collections && (
        <View style={styles.grid} onLayout={onGridLayout}>
          {cellWidth > 0 && collections.map((c) => (
            <View key={c.id} style={cell}>
              <CollectionCard card={collectionCard(c)} onPress={() => go({ name: 'collection', param: c.id })} />
            </View>
          ))}
          {/* Back from `collection-new` mounts this screen again (App keys it by route), so the list reloads. */}
          {cellWidth > 0 && <View style={cell}>
            <NewCard label="Новая подборка" minHeight={NEW_CARD_HEIGHT} onPress={() => go({ name: 'collection-new' })} />
          </View>}
        </View>
      )}
    </ScrollView>
  );
}

/** NewCard as tall as a CollectionCard beside it (a drawing size, not a token). */
const NEW_CARD_HEIGHT = 160;

const styles = StyleSheet.create({
  root: { flex: 1 },
  actions: { flexDirection: 'row', justifyContent: 'space-between', marginBottom: tokens.space.md },
  error: { fontSize: tokens.font.size.sm, color: tokens.colour.terracotta, marginBottom: tokens.space.md },
  chips: { flexDirection: 'row', flexWrap: 'wrap', gap: tokens.space.sm, marginBottom: tokens.space.md },
  statusChip: { flexDirection: 'row', alignItems: 'center', gap: tokens.space.xs },
  grid: {
    flexDirection: 'row',
    flexWrap: 'wrap',
    gap: tokens.space.md,
    marginBottom: tokens.space.lg,
  },
});
