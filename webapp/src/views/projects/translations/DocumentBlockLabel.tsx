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
}: {
  type?: string;
  position?: number;
}) => (
  <Box display="flex" flexWrap="wrap" columnGap={1} alignItems="baseline">
    <Box
      component="span"
      minWidth={0}
      maxWidth="100%"
      overflow="hidden"
      textOverflow="ellipsis"
      whiteSpace="nowrap"
    >
      <BlockType type={type} />
    </Box>
    {position !== undefined && (
      <Box
        component="span"
        color="text.secondary"
        fontSize={13}
        data-cy="document-block-position"
      >
        #{position}
      </Box>
    )}
  </Box>
);
