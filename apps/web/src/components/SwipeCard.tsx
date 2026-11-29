import { Anchor, Badge, Card, Image, ScrollArea, Stack, Text } from '@mantine/core';
import { useDisclosure } from '@mantine/hooks';
import { useEffect, useRef } from 'react';
import { animate, motion, useMotionValue, useTransform, type PanInfo } from 'framer-motion';
import type { PoiSummary, SwipeType } from '../api/types';
import { CATEGORY_LABELS } from '../study/categoryLabels';

const SWIPE_THRESHOLD_X = 120;
// A fast flick counts as a decision even if it doesn't clear the offset threshold.
const SWIPE_VELOCITY_X = 500;

// Longer intros get a Show more / Show less toggle; short ones just render.
const DESCRIPTION_TOGGLE_THRESHOLD = 160;

interface SwipeCardProps {
  poi: PoiSummary;
  distanceLabel: string;
  interactive: boolean;
  offset: number;
  onSwipe?: (type: SwipeType) => void;
  // Set by the deck when a decision comes from a button or arrow key: the card
  // then plays the same visible swipe (badge + fly-off) a drag would, so the
  // decision is readable on screen recordings of the interview.
  forcedDecision?: SwipeType | null;
}

// Hold the badge fully visible briefly before the fly-off.
const FORCED_HOLD_MS = 250;

export function SwipeCard({
  poi,
  distanceLabel,
  interactive,
  offset,
  onSwipe,
  forcedDecision,
}: SwipeCardProps) {
  const [expanded, { toggle: toggleExpanded }] = useDisclosure(false);

  const x = useMotionValue(0);
  const y = useMotionValue(0);
  const rotate = useTransform(x, [-300, 300], [-20, 20]);
  const likeOpacity = useTransform(x, [20, SWIPE_THRESHOLD_X], [0, 1]);
  const nopeOpacity = useTransform(x, [-SWIPE_THRESHOLD_X, -20], [1, 0]);

  // Via a ref so a re-render with a new callback (e.g. an earlier save
  // settling) doesn't restart the animation midway.
  const onSwipeRef = useRef(onSwipe);
  useEffect(() => {
    onSwipeRef.current = onSwipe;
  });

  useEffect(() => {
    if (!forcedDecision) return;
    const direction = forcedDecision === 'LIKE' ? 1 : -1;
    let cancelled = false;
    const tilt = animate(x, direction * (SWIPE_THRESHOLD_X + 30), {
      duration: 0.2,
      ease: 'easeOut',
    });
    let fly: ReturnType<typeof animate> | undefined;
    const timer = window.setTimeout(() => {
      if (cancelled) return;
      fly = animate(x, direction * window.innerWidth * 1.2, {
        duration: 0.35,
        ease: 'easeIn',
        onComplete: () => {
          if (!cancelled) onSwipeRef.current?.(forcedDecision);
        },
      });
    }, 200 + FORCED_HOLD_MS);
    return () => {
      cancelled = true;
      window.clearTimeout(timer);
      tilt.stop();
      fly?.stop();
    };
  }, [forcedDecision, x]);

  function handleDragEnd(_event: unknown, info: PanInfo) {
    if (!onSwipe || forcedDecision) return;
    const isLike = info.offset.x > SWIPE_THRESHOLD_X || info.velocity.x > SWIPE_VELOCITY_X;
    const isDislike = info.offset.x < -SWIPE_THRESHOLD_X || info.velocity.x < -SWIPE_VELOCITY_X;
    if (isLike || isDislike) {
      const type: SwipeType = isLike ? 'LIKE' : 'DISLIKE';
      const flyX = (isLike ? 1 : -1) * window.innerWidth * 1.2;
      animate(x, flyX, { duration: 0.35, ease: 'easeOut', onComplete: () => onSwipe(type) });
    } else {
      // Below threshold: spring back to center instead of snapping, so it
      // doesn't fight the imperative fly-off animation above on a real swipe.
      animate(x, 0, { type: 'spring', stiffness: 500, damping: 30 });
      animate(y, 0, { type: 'spring', stiffness: 500, damping: 30 });
    }
  }

  const description = poi.description?.trim();
  const canToggle = (description?.length ?? 0) > DESCRIPTION_TOGGLE_THRESHOLD;

  return (
    <motion.div
      style={{
        position: 'absolute',
        inset: 0,
        zIndex: 100 - offset,
        pointerEvents: interactive ? 'auto' : 'none',
        x,
        y,
        rotate,
      }}
      initial={false}
      animate={{ scale: 1 - offset * 0.04, y: offset * 12 }}
      drag={interactive && !forcedDecision}
      dragElastic={0.6}
      onDragEnd={handleDragEnd}
      whileDrag={{ cursor: 'grabbing' }}
    >
      <motion.div
        style={{
          position: 'absolute',
          top: 24,
          left: 24,
          zIndex: 10,
          opacity: likeOpacity,
          pointerEvents: 'none',
        }}
      >
        <Badge
          size="xl"
          variant="filled"
          color="green"
          style={{ transform: 'rotate(-15deg)', border: '3px solid var(--mantine-color-green-6)' }}
        >
          INTERESSANT
        </Badge>
      </motion.div>
      <motion.div
        style={{
          position: 'absolute',
          top: 24,
          right: 24,
          zIndex: 10,
          opacity: nopeOpacity,
          pointerEvents: 'none',
        }}
      >
        <Badge
          size="xl"
          variant="filled"
          color="red"
          style={{ transform: 'rotate(15deg)', border: '3px solid var(--mantine-color-red-6)' }}
        >
          NICHT FÜR MICH
        </Badge>
      </motion.div>
      <Card withBorder shadow="md" radius="lg" padding={0} h="100%" style={{ overflow: 'hidden' }}>
        {poi.photoUrl ? (
          <div style={{ height: '68%' }}>
            <Image
              src={poi.photoUrl}
              h="100%"
              alt=""
              draggable={false}
              style={
                {
                  objectFit: 'cover',
                  WebkitUserDrag: 'none',
                  WebkitTouchCallout: 'none',
                } as React.CSSProperties
              }
            />
          </div>
        ) : (
          <div
            style={{
              height: '68%',
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center',
              background: 'var(--mantine-color-gray-1)',
              color: 'var(--mantine-color-gray-6)',
              userSelect: 'none',
            }}
          >
            Kein Foto
          </div>
        )}
        <Stack gap={6} p="md" style={{ minHeight: 0, flex: 1 }}>
          <Badge variant="light">{CATEGORY_LABELS[poi.category]}</Badge>
          <Text fw={700} size="lg">
            {poi.displayName ?? poi.id}
          </Text>
          <Text size="sm" c="dimmed">
            {distanceLabel} von deinem Startpunkt entfernt
          </Text>
          {description && (
            <Stack gap={2} style={{ minHeight: 0, flex: 1 }}>
              {expanded ? (
                <ScrollArea type="auto" style={{ flex: 1, minHeight: 0 }}>
                  <Text size="sm">{description}</Text>
                </ScrollArea>
              ) : (
                <Text size="sm" lineClamp={3}>
                  {description}
                </Text>
              )}
              {/* Toggle + source sit outside the scroll container so they stay put. */}
              {canToggle && (
                <Anchor
                  component="button"
                  type="button"
                  fz="xs"
                  onClick={toggleExpanded}
                  style={{ alignSelf: 'flex-start' }}
                >
                  {expanded ? 'Weniger anzeigen' : 'Mehr anzeigen'}
                </Anchor>
              )}
              <Text size="xs" c="dimmed">
                Quelle: Wikipedia (CC BY-SA)
              </Text>
            </Stack>
          )}
        </Stack>
      </Card>
    </motion.div>
  );
}
