import { Box } from '@mui/material';
import { T } from '@tolgee/react';

const BlockType = ({ type }: { type?: string }) => {
  const heading = type?.match(/^heading(\d)$/);
  if (heading) {
    return (
      <T keyName="document_block_heading" params={{ level: heading[1] }} />
    );
  }
  switch (type) {
    case 'list_item':
      return <T keyName="document_block_list_item" />;
    case 'table_cell':
      return <T keyName="document_block_table_cell" />;
    case 'header':
      return <T keyName="document_block_header" />;
    case 'footer':
      return <T keyName="document_block_footer" />;
    case 'footnote':
      return <T keyName="document_block_footnote" />;
    default:
      return <T keyName="document_block_paragraph" />;
  }
};

/** Keys of a document carry the type of their paragraph in the key description. */
export const DocumentBlockLabel = ({
  type,
  position,
  className,
}: {
  type?: string;
  position?: number;
  className?: string;
}) => (
  <Box
    className={className}
    display="flex"
    columnGap={0.5}
    minWidth={0}
    color="text.secondary"
    fontSize={13}
    whiteSpace="nowrap"
  >
    {position !== undefined && (
      <>
        <span data-cy="document-block-position">#{position}</span>
        <span>·</span>
      </>
    )}
    <Box component="span" overflow="hidden" textOverflow="ellipsis">
      <BlockType type={type} />
    </Box>
  </Box>
);
