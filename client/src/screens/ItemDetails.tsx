// The item card (WR-146), mockup «5 · Карточка вещи — статусы». Draft — вид проверяет Aika. Built from the UI kit only.
// Top to bottom: «‹» back and the StatusBadge with since when; the item's drawing on a taped PaperCard; the name and
// its attribute chips; «Где она сейчас» — the StatusSwitch with the server's `next` and a hint built from it; «С чем
// носить» — the first partner that goes and the first that does not, with the server's reason. Every wardrobe rule
// is the server's (CLAUDE.md: one rule, one place); the words are src/itemCard.ts', the calls src/api/itemCard.ts'.
import { useEffect, useState } from 'react';
import { ScrollView, StyleSheet, Text, View } from 'react-native';
import { type CardExtras, loadCardExtras } from '../api/itemCard.ts';
import { API_URL } from '../config.ts';
import { attributeChips, badgeText, nextHint, sinceText } from '../itemCard.ts';
import type { Item, ItemStatus } from '../items.ts';
import { Button } from '../ui/Button.tsx';
import { Chip } from '../ui/Chip.tsx';
import { ClothingDrawing } from '../ui/ClothingDrawing.tsx';
import { garmentKind } from '../ui/garments.ts';
import { PaperCard } from '../ui/PaperCard.tsx';
import { ScreenTitle } from '../ui/ScreenTitle.tsx';
import { SectionTitle } from '../ui/SectionTitle.tsx';
import { StatusBadge } from '../ui/StatusBadge.tsx';
import { StatusSwitch } from '../ui/StatusSwitch.tsx';
import { tokens } from '../ui/tokens.ts';
import { WhyItFits } from '../ui/WhyItFits.tsx';

/** The item's large drawing on the card, as in the mockup (a drawing size, not a token: DESIGN.md). */
const DRAWING = 150;

/**
 * The server decides which moves are allowed (`next`); a move goes up through `onMove` (the route screen calls
 * `changeStatus` and passes the moved item back). While a change is on its way (`busy`) the switch does nothing; a
 * refused change shows the server's message as is. `onOpenBuilder` opens the outfit builder around this item.
 */
export function ItemDetails({ item, onBack, onMove, onOpenBuilder, busy = false, error = null }: {
  item: Item;
  onBack: () => void;
  onMove: (status: ItemStatus) => void;
  onOpenBuilder?: () => void;
  busy?: boolean;
  error?: string | null;
}) {
  // undefined: still loading (or failed: the card then shows no «since» and no partners, nothing guessed).
  const [extras, setExtras] = useState<CardExtras | undefined>(undefined);

  useEffect(() => {
    setExtras(undefined);
    // An answer for an earlier item or status that arrives late is dropped.
    let live = true;
    loadCardExtras(API_URL, item)
      .then((x) => { if (live) setExtras(x); })
      .catch(() => { if (live) setExtras(undefined); });
    return () => { live = false; };
  }, [item.id, item.status]);

  const kind = garmentKind(item.type, item.cut);
  const since = extras?.since ?? null;
  const tail = sinceText(since);

  return (
    <ScrollView contentContainerStyle={styles.content}>
      <View style={styles.top}>
        <Button label="‹" kind="quiet" onPress={onBack} />
        {/* StatusBadge shows only the status word; «с 1 декабря» stands next to it (DECISIONS.md, WR-146). */}
        <View style={styles.badgeRow} accessible accessibilityLabel={badgeText(item.status, since)}>
          <StatusBadge status={item.status} />
          {tail !== null && <Text style={styles.since}>{tail}</Text>}
        </View>
      </View>
      <PaperCard tape="left" style={styles.drawingCard}>
        {kind && <ClothingDrawing kind={kind} colour={item.colour} size={DRAWING} striped={item.pattern === 'STRIPED'} />}
      </PaperCard>
      <ScreenTitle title={item.name} />
      <View style={styles.chips}>
        {attributeChips(item).map((c) => <Chip key={c} label={c} />)}
      </View>

      <SectionTitle title="Где она сейчас" />
      <StatusSwitch status={item.status} next={item.next} onMove={onMove} busy={busy} />
      <Text style={styles.hint}>{nextHint(item.next)}</Text>
      {error !== null && <Text style={styles.error}>{error}</Text>}

      {extras !== undefined && (
        <>
          <SectionTitle
            title="С чем носить"
            link={{ label: `все ${extras.goesCount}`, onPress: () => onOpenBuilder?.() }}
          />
          {extras.lines.length > 0 && (
            <PaperCard style={styles.whyCard}>
              <WhyItFits lines={extras.lines.map((l) => ({ rule: l.name, fits: l.fits, reason: l.reason }))} />
            </PaperCard>
          )}
        </>
      )}
    </ScrollView>
  );
}

const styles = StyleSheet.create({
  content: { paddingBottom: tokens.space.xl },
  top: { flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center' },
  badgeRow: { flexDirection: 'row', alignItems: 'center', gap: tokens.space.xs },
  since: { fontSize: tokens.font.size.xs, fontWeight: '700', color: tokens.colour['ink-soft'] },
  drawingCard: { marginTop: tokens.space.md, alignItems: 'center', padding: tokens.space.lg },
  chips: { flexDirection: 'row', flexWrap: 'wrap', gap: tokens.space.xs, marginTop: tokens.space.xs },
  hint: {
    marginTop: tokens.space.xs,
    marginHorizontal: tokens.space.xxs,
    fontSize: tokens.font.size.xs,
    color: tokens.colour['ink-soft'],
  },
  error: { marginTop: tokens.space.sm, fontSize: tokens.font.size.sm, color: tokens.colour.terracotta },
  whyCard: { paddingVertical: tokens.space.sm },
});
