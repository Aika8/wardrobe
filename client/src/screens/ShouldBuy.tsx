// Route `buy` (WR-149, wardrobe action «Нужно ли?»). Draft — вид проверяет Aika: there is no mockup, the screen is
// built only from DESIGN.md components. She describes the candidate with chips (no text field); the verdict is the
// server's (`POST /buy/check`, WR-092) and the screen only words it. Nothing is stored.
import { useRef, useState } from 'react';
import { ScrollView, StyleSheet, Text, View } from 'react-native';
import { checkBuy } from '../api/buy.ts';
import { failureText } from '../builder.ts';
import {
  ANSWER_TITLE,
  BUY_OPTIONS,
  type BuyCheck,
  type CandidateDraft,
  candidateComplete,
  EMPTY_DRAFT,
  latestOnly,
  reasonLines,
  toggleSeason,
} from '../buy.ts';
import { API_URL } from '../config.ts';
import { COLOUR_LABEL, FABRIC_LABEL, FORMALITY_LABEL, PATTERN_LABEL, SEASON_LABEL, TYPE_LABEL } from '../labels.ts';
import type { ScreenProps } from '../nav.ts';
import { Button } from '../ui/Button.tsx';
import { Chip } from '../ui/Chip.tsx';
import { ItemThumb } from '../ui/ItemThumb.tsx';
import { PaperCard } from '../ui/PaperCard.tsx';
import { ScreenTitle } from '../ui/ScreenTitle.tsx';
import { SectionTitle } from '../ui/SectionTitle.tsx';
import { tokens } from '../ui/tokens.ts';

type OneField = 'type' | 'colour' | 'pattern' | 'fabric' | 'formality';

const SINGLE: { field: OneField; title: string; labels: Record<string, string> }[] = [
  { field: 'type', title: 'Что это', labels: TYPE_LABEL },
  { field: 'colour', title: 'Цвет', labels: COLOUR_LABEL },
  { field: 'pattern', title: 'Узор', labels: PATTERN_LABEL },
  { field: 'fabric', title: 'Ткань', labels: FABRIC_LABEL },
];

export function ShouldBuy({ back }: ScreenProps) {
  const [draft, setDraft] = useState<CandidateDraft>(EMPTY_DRAFT);
  const [answer, setAnswer] = useState<BuyCheck | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [checking, setChecking] = useState(false);
  const latest = useRef(latestOnly()).current;

  const change = (next: CandidateDraft) => {
    latest.drop();
    setChecking(false);
    setDraft(next);
    setAnswer(null);
    setError(null);
  };

  const check = () => {
    if (checking || !candidateComplete(draft)) return;
    const ticket = latest.next();
    setChecking(true);
    setError(null);
    checkBuy(API_URL, draft)
      .then((a) => {
        if (latest.isCurrent(ticket)) setAnswer(a);
      })
      .catch((e: unknown) => {
        if (latest.isCurrent(ticket)) setError(failureText(e));
      })
      .finally(() => {
        if (latest.isCurrent(ticket)) setChecking(false);
      });
  };

  const chipRow = (field: OneField, labels: Record<string, string>) => (
    <View style={styles.chips}>
      {(BUY_OPTIONS[field] as readonly string[]).map((v) => (
        <Chip
          key={v}
          label={labels[v] ?? v}
          selected={draft[field] === v}
          onPress={() => change({ ...draft, [field]: draft[field] === v ? undefined : v })}
        />
      ))}
    </View>
  );

  const ready = candidateComplete(draft);
  return (
    <View style={styles.root} testID="screen">
      <ScrollView contentContainerStyle={styles.content}>
        <View style={styles.header}>
          <Button label="‹" kind="quiet" onPress={back} />
          <View style={styles.title}>
            <ScreenTitle title="Нужно ли?" />
          </View>
        </View>
        {SINGLE.map((s) => (
          <View key={s.field} style={styles.section}>
            <SectionTitle title={s.title} />
            {chipRow(s.field, s.labels)}
          </View>
        ))}
        <View style={styles.section}>
          <SectionTitle title="Сезоны" />
          <View style={styles.chips}>
            {BUY_OPTIONS.seasons.map((s) => (
              <Chip key={s} label={SEASON_LABEL[s]} selected={draft.seasons.includes(s)} onPress={() => change(toggleSeason(draft, s))} />
            ))}
          </View>
        </View>
        <View style={styles.section}>
          <SectionTitle title="Строгость" />
          {chipRow('formality', FORMALITY_LABEL)}
        </View>
        <View style={styles.section}>
          <Button label="Проверить" kind={ready ? 'primary' : 'quiet'} onPress={check} />
        </View>
        {error !== null && <Text style={styles.error}>{error}</Text>}
        {answer !== null && (
          <PaperCard tape="left" style={styles.card}>
            <SectionTitle title={ANSWER_TITLE[answer.answer]} />
            {reasonLines(answer).map((line, i) => (
              <Text key={i} style={[styles.line, i > 0 && styles.ruled]}>
                {line}
              </Text>
            ))}
            {answer.similar.length > 0 && (
              <View style={styles.section}>
                <SectionTitle title="Похожие" />
                <View style={styles.thumbs}>
                  {answer.similar.map((item) => (
                    <ItemThumb key={item.id} item={item} withStatus />
                  ))}
                </View>
              </View>
            )}
            {answer.pairs.length > 0 && (
              <View style={styles.section}>
                <SectionTitle title="С чем носить" />
                <View style={styles.thumbs}>
                  {answer.pairs.map((p) => (
                    <ItemThumb key={p.item.id} item={p.item} />
                  ))}
                </View>
              </View>
            )}
          </PaperCard>
        )}
      </ScrollView>
    </View>
  );
}

const styles = StyleSheet.create({
  root: { flex: 1 },
  content: { paddingBottom: tokens.space.lg },
  header: { flexDirection: 'row', alignItems: 'center', gap: tokens.space.sm },
  title: { flex: 1 },
  section: { marginTop: tokens.space.md },
  chips: { flexDirection: 'row', flexWrap: 'wrap', gap: tokens.space.sm },
  thumbs: { flexDirection: 'row', flexWrap: 'wrap', gap: tokens.space.sm },
  card: { marginTop: tokens.space.lg },
  line: { fontSize: tokens.font.size.sm, color: tokens.colour.ink, paddingVertical: tokens.space.xs },
  ruled: { borderTopWidth: tokens.line.hair, borderStyle: 'dashed', borderTopColor: tokens.colour.rule },
  error: { marginTop: tokens.space.sm, fontSize: tokens.font.size.sm, color: tokens.colour.terracotta },
});
