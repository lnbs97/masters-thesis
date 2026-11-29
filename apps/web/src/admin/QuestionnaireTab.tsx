import { Badge, Table, Text } from '@mantine/core';
import type { QuestionnaireBlock } from '../api/adminTypes';
import type { QuestionnaireItem } from '../api/types';
import { BLOCK_COLORS, BLOCK_LABELS, ITEM_LABELS } from './labels';
import { valueFor } from './questionnaire';

const ITEM_ORDER = Object.keys(ITEM_LABELS) as QuestionnaireItem[];

// 1 (red) .. 5 (green) on the Likert scale.
const VALUE_COLORS = ['red', 'orange', 'yellow', 'lime', 'green'] as const;

export function QuestionnaireTab({ blocks }: { blocks: QuestionnaireBlock[] }) {
  if (blocks.length === 0) return <Text c="dimmed">Noch keine Fragebogenantworten.</Text>;

  return (
    <Table verticalSpacing="sm" maw={720}>
      <Table.Thead>
        <Table.Tr>
          <Table.Th>Item</Table.Th>
          {blocks.map((block) => (
            <Table.Th key={block.blockPosition} ta="center">
              Block {block.blockPosition}
              <br />
              <Badge color={BLOCK_COLORS[block.blockType]} variant="light" size="sm">
                {BLOCK_LABELS[block.blockType]}
              </Badge>
            </Table.Th>
          ))}
        </Table.Tr>
      </Table.Thead>
      <Table.Tbody>
        {ITEM_ORDER.map((item) => (
          <Table.Tr key={item}>
            <Table.Td>{ITEM_LABELS[item]}</Table.Td>
            {blocks.map((block) => {
              const value = valueFor(block, item);
              return (
                <Table.Td key={block.blockPosition} ta="center">
                  {value === null ? (
                    '–'
                  ) : (
                    <Badge color={VALUE_COLORS[value - 1]} variant="filled" size="lg" circle>
                      {value}
                    </Badge>
                  )}
                </Table.Td>
              );
            })}
          </Table.Tr>
        ))}
      </Table.Tbody>
    </Table>
  );
}
