-- Update properties_type_check constraint to include all valid property types
ALTER TABLE properties DROP CONSTRAINT IF EXISTS properties_type_check;

ALTER TABLE properties ADD CONSTRAINT properties_type_check 
CHECK (type IN (
    'APARTMENT',
    'VILLA', 
    'HOUSE',
    'PLOT',
    'COMMERCIAL',
    'OFFICE_SPACE',
    'SHOP',
    'WAREHOUSE',
    'FARMLAND',
    'PG_HOSTEL',
    'CONDO',
    'MULTI_FAMILY_HOME',
    'SINGLE_FAMILY_HOME',
    'STUDIO',
    'LAND'
)); 